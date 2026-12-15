package com.titangym.ecommerce.service;

import com.titangym.ecommerce.model.OrderEntity;
import com.titangym.ecommerce.model.OrderItemEntity;
import com.titangym.ecommerce.model.PendingCheckoutEntity;
import com.titangym.ecommerce.repository.OrderRepository;
import com.titangym.ecommerce.repository.PendingCheckoutRepository;
import com.titangym.ecommerce.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Turns a paid Stripe Checkout Session into an order in one transaction: the order and its lines (from the
 * {@code pending_checkout} snapshot), the stock decrement and the cart clean-up all commit together or not at all.
 */
@Component
public class OrderWriter {

    private static final Logger log = LoggerFactory.getLogger(OrderWriter.class);
    private static final String CURRENCY = "INR";

    private final OrderRepository orderRepository;
    private final PendingCheckoutRepository pendingCheckoutRepository;
    private final ProductRepository productRepository;
    private final CartCheckoutWriter cartCheckoutWriter;
    private final Clock clock;

    public OrderWriter(OrderRepository orderRepository,
                       PendingCheckoutRepository pendingCheckoutRepository,
                       ProductRepository productRepository,
                       CartCheckoutWriter cartCheckoutWriter,
                       Clock clock) {
        this.orderRepository = orderRepository;
        this.pendingCheckoutRepository = pendingCheckoutRepository;
        this.productRepository = productRepository;
        this.cartCheckoutWriter = cartCheckoutWriter;
        this.clock = clock;
    }

    /**
     * Creates the order for a paid session, or returns the existing one.
     *
     * @param charge what Stripe reports it charged, or null when not known; a mismatch with the pending lines
     *               still creates the order (the customer paid) but flags it for a person to check
     * @return the order id; empty when the session has no pending checkout (created before orders existed)
     * @throws org.springframework.dao.DataIntegrityViolationException when a concurrent call inserted the order for
     *         the same session first; this transaction then rolls back, so stock and cart change only once
     */
    @Transactional
    public Optional<Long> createOrder(String stripeSessionId, StripeCharge charge) {
        Optional<OrderEntity> existing = orderRepository.findByStripeSessionId(stripeSessionId);
        if (existing.isPresent()) {
            return existing.map(OrderEntity::getId);
        }
        Optional<PendingCheckoutEntity> found = pendingCheckoutRepository.findByStripeSessionId(stripeSessionId);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        PendingCheckoutEntity pending = found.get();
        List<PendingLine> lines = PendingLine.fromJson(pending.getItemsJson());

        OrderEntity order = new OrderEntity(pending.getUserId(), stripeSessionId, CURRENCY,
                pending.getShipping() == null ? null : pending.getShipping().copy(), clock.instant());
        for (PendingLine line : lines) {
            order.addItem(new OrderItemEntity(line.productId(), line.name(), line.unitPricePaise(), line.quantity(),
                    line.imageUrl()));
        }
        // Insert first: the unique stripe_session_id makes a concurrent duplicate wait here, then fail.
        orderRepository.saveAndFlush(order);

        if (charge != null && !charge.matches(order.getTotalPaise())) {
            order.markNeedsAttention();
            log.warn("order_amount_mismatch orderId={} sessionId={}", order.getId(), stripeSessionId);
        }
        decrementStock(order, lines);
        cartCheckoutWriter.removePaidLines(pending.getUserId(), stripeSessionId, paidCartLines(lines));
        pendingCheckoutRepository.deleteById(pending.getId());
        log.info("order_created orderId={} lines={} needsAttention={}", order.getId(), lines.size(),
                order.isNeedsAttention());
        return Optional.of(order.getId());
    }

    /** Locks products in id order (no deadlocks between orders) and never takes stock below zero. */
    private void decrementStock(OrderEntity order, List<PendingLine> lines) {
        Map<Long, Integer> quantityByProduct = new TreeMap<>();
        lines.forEach(line -> quantityByProduct.merge(line.productId(), line.quantity(), Integer::sum));
        quantityByProduct.forEach((productId, quantity) -> productRepository.findByIdForUpdate(productId)
                .ifPresentOrElse(product -> {
                    if (product.getQuantity() < quantity) {
                        product.setQuantity(0);
                        order.markNeedsAttention();
                        log.warn("order_stock_short orderId={} productId={}", order.getId(), productId);
                    } else {
                        product.setQuantity(product.getQuantity() - quantity);
                    }
                }, () -> {
                    order.markNeedsAttention();
                    log.warn("order_product_missing orderId={} productId={}", order.getId(), productId);
                }));
        // Flush now: the cart clean-up below clears the persistence context.
        orderRepository.flush();
    }

    private static Map<Long, Integer> paidCartLines(List<PendingLine> lines) {
        Map<Long, Integer> paid = new LinkedHashMap<>();
        lines.stream().filter(line -> line.cartLineId() != null)
                .forEach(line -> paid.merge(line.cartLineId(), line.quantity(), Integer::sum));
        return paid;
    }
}
