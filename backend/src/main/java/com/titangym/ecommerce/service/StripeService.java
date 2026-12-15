package com.titangym.ecommerce.service;

import com.stripe.exception.InvalidRequestException;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import com.titangym.ecommerce.dto.CheckoutRequestDTO;
import com.titangym.ecommerce.exception.BadRequestException;
import com.titangym.ecommerce.exception.ConflictException;
import com.titangym.ecommerce.exception.NotFoundException;
import com.titangym.ecommerce.model.CartItemEntity;
import com.titangym.ecommerce.model.PendingCheckoutEntity;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.model.ShippingAddress;
import com.titangym.ecommerce.repository.CartItemRepository;
import com.titangym.ecommerce.repository.PendingCheckoutRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Creates Stripe Checkout Sessions from the caller's server-side cart and turns them into orders once Stripe
 * reports the session as paid. Prices, product names and redirect URLs never come from the client.
 */
@Service
public class StripeService {

    static final String META_USER_ID = "userId";
    static final String META_CART_ITEMS = "cartItems";
    private static final String CURRENCY = "inr";
    private static final String PAID = "paid";
    private static final int MAX_LINES = 40;
    private static final int STRIPE_METADATA_VALUE_LIMIT = 500;
    /** Stripe's minimum is 30 minutes; one extra minute avoids rejection from clock skew. */
    private static final Duration SESSION_LIFETIME = Duration.ofMinutes(31);
    private static final String TOO_MANY_LINES = "Your cart has too many different items. Check out up to 40 at a time.";
    private static final String SESSION_NOT_FOUND = "Checkout session not found.";

    private final StripeGateway stripeGateway;
    private final CartItemRepository cartItemRepository;
    private final CartCheckoutWriter cartCheckoutWriter;
    private final PendingCheckoutRepository pendingCheckoutRepository;
    private final OrderFulfillmentService orderFulfillmentService;
    private final Clock clock;
    private final String frontendUrl;

    public StripeService(StripeGateway stripeGateway,
                         CartItemRepository cartItemRepository,
                         CartCheckoutWriter cartCheckoutWriter,
                         PendingCheckoutRepository pendingCheckoutRepository,
                         OrderFulfillmentService orderFulfillmentService,
                         Clock clock,
                         @Value("${app.frontend-url}") String frontendUrl) {
        this.stripeGateway = stripeGateway;
        this.cartItemRepository = cartItemRepository;
        this.cartCheckoutWriter = cartCheckoutWriter;
        this.pendingCheckoutRepository = pendingCheckoutRepository;
        this.orderFulfillmentService = orderFulfillmentService;
        this.clock = clock;
        this.frontendUrl = frontendUrl.endsWith("/")
                ? frontendUrl.substring(0, frontendUrl.length() - 1)
                : frontendUrl;
    }

    /**
     * Builds a Checkout Session for everything in the user's cart and records what it charges for
     * ({@code pending_checkout}), so the order later matches the payment. The URL is returned only after that
     * record is saved, so the customer can never pay for a session without one.
     *
     * @return the Stripe-hosted checkout URL
     */
    public String createCheckoutSession(Long userId, CheckoutRequestDTO request) throws StripeException {
        List<CartItemEntity> lines = cartItemRepository.findByUserId(userId);
        if (lines.isEmpty()) {
            throw new BadRequestException("Your cart is empty.");
        }
        if (lines.size() > MAX_LINES) {
            throw new BadRequestException(TOO_MANY_LINES);
        }
        String cartItems = lines.stream()
                .map(line -> line.getId() + ":" + line.getQuantity())
                .collect(Collectors.joining(","));
        if (cartItems.length() > STRIPE_METADATA_VALUE_LIMIT) {
            throw new BadRequestException(TOO_MANY_LINES);
        }

        SessionCreateParams.Builder builder = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl(frontendUrl + "/success?session_id={CHECKOUT_SESSION_ID}")
                .setCancelUrl(frontendUrl + "/cancel")
                .setExpiresAt(Instant.now().plus(SESSION_LIFETIME).getEpochSecond())
                .setCustomerEmail(request.email())
                .setPaymentIntentData(SessionCreateParams.PaymentIntentData.builder()
                        .setShipping(shipping(request))
                        .build())
                .putMetadata(META_USER_ID, String.valueOf(userId))
                .putMetadata(META_CART_ITEMS, cartItems);

        List<PendingLine> charged = new ArrayList<>();
        for (CartItemEntity line : lines) {
            ProductEntity product = line.getProduct();
            BigDecimal price = product.getPrice();
            if (price == null || price.signum() <= 0 || line.getQuantity() < 1) {
                throw new BadRequestException(product.getName() + " can't be bought right now. Remove it from your cart.");
            }
            // FR-009: every line is checked against current stock before Stripe is called.
            if (product.getQuantity() <= 0) {
                throw new ConflictException(product.getName() + " is sold out. Remove it from your cart.");
            }
            if (product.getQuantity() < line.getQuantity()) {
                throw new ConflictException("Only " + product.getQuantity() + " left of " + product.getName()
                        + ". Update your cart.");
            }
            builder.addLineItem(SessionCreateParams.LineItem.builder()
                    .setQuantity((long) line.getQuantity())
                    .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                            .setCurrency(CURRENCY)
                            .setUnitAmount(toPaise(price))
                            .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                    .setName(product.getName())
                                    .build())
                            .build())
                    .build());
            charged.add(new PendingLine(line.getId(), product.getId(), product.getName(), toPaise(price),
                    line.getQuantity(), product.getImageUrl()));
        }

        Session session = stripeGateway.createSession(builder.build());
        pendingCheckoutRepository.save(new PendingCheckoutEntity(session.getId(), userId, PendingLine.toJson(charged),
                shippingAddress(request), clock.instant()));
        return session.getUrl();
    }

    /**
     * Creates the order for the caller's paid session (or finds the one the webhook already created). Safe to call
     * more than once or concurrently. Not transactional: the Stripe call happens outside any DB transaction, and
     * the order is written in {@link OrderWriter}'s own short transaction.
     *
     * @return the order id; null only for a session started before orders existed (its cart lines are still removed)
     */
    public Long confirmCheckout(Long userId, String sessionId) throws StripeException {
        Session session;
        try {
            session = stripeGateway.retrieveSession(sessionId);
        } catch (InvalidRequestException e) {
            throw new NotFoundException(SESSION_NOT_FOUND);
        }
        Map<String, String> metadata = session.getMetadata();
        if (metadata == null || !String.valueOf(userId).equals(metadata.get(META_USER_ID))) {
            throw new NotFoundException(SESSION_NOT_FOUND);
        }
        if (!PAID.equals(session.getPaymentStatus())) {
            throw new BadRequestException("Payment isn't complete yet.");
        }

        return fulfillPaidSession(sessionId, metadata,
                new StripeCharge(session.getAmountTotal(), session.getCurrency()));
    }

    /**
     * Fulfils a session Stripe reports as paid (from confirm or the webhook).
     *
     * @param metadata the session's metadata, used only for sessions started before orders existed
     * @param charge   Stripe's amount_total and currency, cross-checked against the order
     * @return the order id, or null for such an older session
     */
    public Long fulfillPaidSession(String sessionId, Map<String, String> metadata, StripeCharge charge) {
        Optional<Long> orderId = orderFulfillmentService.fulfill(sessionId, charge);
        if (orderId.isPresent()) {
            return orderId.get();
        }
        Long userId = parseUserId(metadata);
        Map<Long, Integer> paidQuantities = parseCartItems(metadata == null ? null : metadata.get(META_CART_ITEMS));
        if (userId != null && !paidQuantities.isEmpty()) {
            try {
                cartCheckoutWriter.removePaidLines(userId, sessionId, paidQuantities);
            } catch (DataIntegrityViolationException e) {
                // A concurrent confirm recorded this session first and applied it; nothing left to do.
            }
        }
        return null;
    }

    private static Long parseUserId(Map<String, String> metadata) {
        if (metadata == null || metadata.get(META_USER_ID) == null) {
            return null;
        }
        try {
            return Long.valueOf(metadata.get(META_USER_ID));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static long toPaise(BigDecimal rupees) {
        return rupees.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
    }

    private static ShippingAddress shippingAddress(CheckoutRequestDTO request) {
        return new ShippingAddress(request.name(), "+91" + request.normalisedPhone(), request.address(),
                request.city(), request.state(), request.postal());
    }

    private static SessionCreateParams.PaymentIntentData.Shipping shipping(CheckoutRequestDTO request) {
        return SessionCreateParams.PaymentIntentData.Shipping.builder()
                .setName(request.name())
                .setPhone("+91" + request.normalisedPhone())
                .setAddress(SessionCreateParams.PaymentIntentData.Shipping.Address.builder()
                        .setLine1(request.address())
                        .setCity(request.city())
                        .setState(request.state())
                        .setPostalCode(request.postal())
                        .setCountry("IN")
                        .build())
                .build();
    }

    /** Parses "lineId:qty,lineId:qty", written only by this service; anything malformed is skipped. */
    private static Map<Long, Integer> parseCartItems(String csv) {
        Map<Long, Integer> paid = new LinkedHashMap<>();
        if (csv == null || csv.isBlank()) {
            return paid;
        }
        for (String entry : csv.split(",")) {
            String[] parts = entry.trim().split(":");
            if (parts.length != 2) {
                continue;
            }
            try {
                int qty = Integer.parseInt(parts[1]);
                if (qty > 0) {
                    paid.put(Long.valueOf(parts[0]), qty);
                }
            } catch (NumberFormatException ignored) {
                // skip malformed entry
            }
        }
        return paid;
    }
}
