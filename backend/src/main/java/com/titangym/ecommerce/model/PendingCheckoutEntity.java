package com.titangym.ecommerce.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * What a Stripe Checkout Session charged for, written right after the session is created: the lines
 * (product, name, unit price in paise, quantity, image, cart line) as JSON, and the shipping address the
 * customer entered. The order is built from this row, so it matches the payment even if prices change.
 * Deleted once the order exists, when Stripe reports the session expired, or after the retention period.
 */
@Entity
@Table(name = "pending_checkout",
        uniqueConstraints = @UniqueConstraint(name = "uq_pending_checkout_stripe_session_id", columnNames = "stripe_session_id"),
        indexes = @Index(name = "idx_pending_checkout_created_at", columnList = "created_at"))
public class PendingCheckoutEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "stripe_session_id", nullable = false, length = 255)
    private String stripeSessionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "items_json", nullable = false, columnDefinition = "text")
    private String itemsJson;

    @Embedded
    private ShippingAddress shipping;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PendingCheckoutEntity() {
    }

    public PendingCheckoutEntity(String stripeSessionId, Long userId, String itemsJson, ShippingAddress shipping,
                                 Instant createdAt) {
        this.stripeSessionId = stripeSessionId;
        this.userId = userId;
        this.itemsJson = itemsJson;
        this.shipping = shipping;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getStripeSessionId() {
        return stripeSessionId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getItemsJson() {
        return itemsJson;
    }

    public ShippingAddress getShipping() {
        return shipping;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
