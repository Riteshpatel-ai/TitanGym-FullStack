package com.titangym.ecommerce.service;

import com.stripe.exception.EventDataObjectDeserializationException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.titangym.ecommerce.exception.BadRequestException;
import com.titangym.ecommerce.exception.ServiceUnavailableException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Handles signed Stripe webhook events. Only the signature makes an event trusted: an unsigned or wrongly signed
 * payload is rejected before anything in it is read. Paid checkout sessions become orders through the same
 * idempotent path as {@code /stripe/confirm}.
 */
@Service
public class StripeWebhookService {

    static final String SESSION_COMPLETED = "checkout.session.completed";
    static final String ASYNC_PAYMENT_SUCCEEDED = "checkout.session.async_payment_succeeded";
    static final String SESSION_EXPIRED = "checkout.session.expired";
    private static final String PAID = "paid";
    private static final String INVALID_SIGNATURE = "Invalid signature.";

    private static final Logger log = LoggerFactory.getLogger(StripeWebhookService.class);

    private final String webhookSecret;
    private final StripeService stripeService;
    private final CheckoutRetentionService checkoutRetention;

    public StripeWebhookService(@Value("${app.stripe.webhook-secret:}") String webhookSecret,
                                StripeService stripeService,
                                CheckoutRetentionService checkoutRetention) {
        this.webhookSecret = webhookSecret == null ? "" : webhookSecret.trim();
        this.stripeService = stripeService;
        this.checkoutRetention = checkoutRetention;
    }

    @PostConstruct
    void warnWhenNotConfigured() {
        if (webhookSecret.isEmpty()) {
            log.warn("stripe_webhook_disabled reason=STRIPE_WEBHOOK_SECRET is not set; "
                    + "POST /api/v1/stripe/webhook answers 503 and orders are created only by /stripe/confirm");
        }
    }

    /**
     * @throws ServiceUnavailableException when no webhook secret is configured
     * @throws BadRequestException         when the signature is missing or wrong
     */
    public void handle(String payload, String signatureHeader) {
        if (webhookSecret.isEmpty()) {
            throw new ServiceUnavailableException("Stripe webhooks are not configured.");
        }
        if (payload == null || signatureHeader == null || signatureHeader.isBlank()) {
            throw new BadRequestException(INVALID_SIGNATURE);
        }
        Event event;
        try {
            event = Webhook.constructEvent(payload, signatureHeader, webhookSecret);
        } catch (SignatureVerificationException | RuntimeException e) {
            // RuntimeException: the SDK parses the JSON before it checks the signature, so junk fails to parse.
            log.warn("stripe_webhook_rejected reason={}", e.getClass().getSimpleName());
            throw new BadRequestException(INVALID_SIGNATURE);
        }

        String type = event.getType();
        if (SESSION_COMPLETED.equals(type) || ASYNC_PAYMENT_SUCCEEDED.equals(type)) {
            Session session = session(event);
            // "completed" also fires for delayed methods that are not paid yet; async_payment_succeeded follows.
            if (PAID.equals(session.getPaymentStatus())) {
                Long orderId = stripeService.fulfillPaidSession(session.getId(), session.getMetadata(),
                        new StripeCharge(session.getAmountTotal(), session.getCurrency()));
                log.info("stripe_webhook_fulfilled eventId={} type={} orderId={}", event.getId(), type, orderId);
            }
        } else if (SESSION_EXPIRED.equals(type)) {
            // Never paid: its pending row (with the shipping address) is no longer needed.
            checkoutRetention.discardPending(session(event).getId());
        }
    }

    private static Session session(Event event) {
        EventDataObjectDeserializer data = event.getDataObjectDeserializer();
        StripeObject object = data.getObject().orElseGet(() -> {
            // The event's API version differs from the SDK's; a Checkout Session's id, status and metadata
            // are stable across versions.
            try {
                return data.deserializeUnsafe();
            } catch (EventDataObjectDeserializationException e) {
                throw new BadRequestException("Unreadable event.");
            }
        });
        if (object instanceof Session session) {
            return session;
        }
        throw new BadRequestException("Unexpected event object.");
    }
}
