package com.titangym.ecommerce.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * A Stripe Checkout Session whose payment has already been applied to the cart. The unique session id makes
 * a repeated or concurrent confirm a no-op.
 */
@Entity
@Table(name = "processed_checkout",
        uniqueConstraints = @UniqueConstraint(name = "uq_processed_checkout_stripe_session_id", columnNames = "stripe_session_id"),
        // processed_at is the row's creation time; the retention purge filters on it.
        indexes = @Index(name = "idx_processed_checkout_processed_at", columnList = "processed_at"))
public class ProcessedCheckoutEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "stripe_session_id", nullable = false, length = 255)
    private String stripeSessionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    protected ProcessedCheckoutEntity() {
    }

    public ProcessedCheckoutEntity(String stripeSessionId, Long userId, Instant processedAt) {
        this.stripeSessionId = stripeSessionId;
        this.userId = userId;
        this.processedAt = processedAt;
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

    public Instant getProcessedAt() {
        return processedAt;
    }
}
