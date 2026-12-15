package com.titangym.ecommerce.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * A paid order. One per Stripe Checkout Session (unique {@code stripe_session_id}), so a confirm and a
 * webhook for the same payment can never create two. Money is stored as integer paise.
 */
@Entity
@Table(name = "orders",
        uniqueConstraints = @UniqueConstraint(name = "uq_orders_stripe_session_id", columnNames = "stripe_session_id"),
        indexes = @Index(name = "idx_orders_user_created_id", columnList = "user_id, created_at, id"))
public class OrderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "stripe_session_id", nullable = false, length = 255)
    private String stripeSessionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Column(name = "total_paise", nullable = false)
    private long totalPaise;

    @Column(nullable = false, length = 3)
    private String currency;

    @Embedded
    private ShippingAddress shipping;

    /** True when stock was short for at least one line: the customer paid, so a person must follow up. */
    @Column(name = "needs_attention", nullable = false)
    private boolean needsAttention;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<OrderItemEntity> items = new ArrayList<>();

    protected OrderEntity() {
    }

    public OrderEntity(Long userId, String stripeSessionId, String currency, ShippingAddress shipping, Instant createdAt) {
        this.userId = userId;
        this.stripeSessionId = stripeSessionId;
        this.status = OrderStatus.PAID;
        this.currency = currency;
        this.shipping = shipping;
        this.createdAt = createdAt;
    }

    /** Adds a line and keeps the total in step. */
    public void addItem(OrderItemEntity item) {
        item.setOrder(this);
        items.add(item);
        totalPaise += item.getUnitPricePaise() * item.getQuantity();
    }

    public void markNeedsAttention() {
        this.needsAttention = true;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getStripeSessionId() {
        return stripeSessionId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public long getTotalPaise() {
        return totalPaise;
    }

    public String getCurrency() {
        return currency;
    }

    public ShippingAddress getShipping() {
        return shipping;
    }

    public boolean isNeedsAttention() {
        return needsAttention;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<OrderItemEntity> getItems() {
        return items;
    }
}
