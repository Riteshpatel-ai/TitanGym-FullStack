package com.titangym.ecommerce.service;

import com.titangym.ecommerce.model.CartItemEntity;
import com.titangym.ecommerce.model.OrderEntity;
import com.titangym.ecommerce.model.PendingCheckoutEntity;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.model.ShippingAddress;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.repository.CartItemRepository;
import com.titangym.ecommerce.repository.OrderRepository;
import com.titangym.ecommerce.repository.PendingCheckoutRepository;
import com.titangym.ecommerce.repository.ProcessedCheckoutRepository;
import com.titangym.ecommerce.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The real OrderWriter + OrderFulfillmentService + CartCheckoutWriter on in-memory H2: order snapshot, stock,
 * cart clean-up and idempotency (confirm then webhook for the same Stripe session).
 */
@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Import({OrderWriter.class, OrderFulfillmentService.class, CartCheckoutWriter.class,
        OrderFulfillmentJpaTest.FixedClock.class})
class OrderFulfillmentJpaTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    @TestConfiguration
    static class FixedClock {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    private TestEntityManager em;
    @Autowired
    private OrderFulfillmentService fulfillment;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private ProductRepository products;
    @Autowired
    private CartItemRepository cartItems;
    @Autowired
    private PendingCheckoutRepository pending;
    @Autowired
    private ProcessedCheckoutRepository processed;

    private UserEntity alice;
    private ProductEntity gloves;
    private ProductEntity creatine;
    private CartItemEntity glovesLine;
    private CartItemEntity creatineLine;

    @BeforeEach
    void setUp() {
        alice = em.persist(new UserEntity("test-alice", "hashed", "alice@example.test"));
        gloves = em.persist(new ProductEntity("Weightlifting Gloves", "d", new BigDecimal("499"), "/g.jpg", "accessories", 50));
        creatine = em.persist(new ProductEntity("Creatine", "d", new BigDecimal("999"), "/c.jpg", "supplements", 3));
        glovesLine = em.persist(new CartItemEntity(alice, gloves, 2));
        creatineLine = em.persist(new CartItemEntity(alice, creatine, 1));
        em.flush();
    }

    private void pendingCheckout(String sessionId, int creatineQty) {
        List<PendingLine> lines = List.of(
                new PendingLine(glovesLine.getId(), gloves.getId(), "Weightlifting Gloves", 49_900L, 2, "/g.jpg"),
                new PendingLine(creatineLine.getId(), creatine.getId(), "Creatine", 99_900L, creatineQty, "/c.jpg"));
        em.persist(new PendingCheckoutEntity(sessionId, alice.getId(), PendingLine.toJson(lines),
                new ShippingAddress("Test Buyer", "+919876543210", "1 Test Street", "Testcity", "Teststate", "400001"),
                NOW));
        em.flush();
    }

    @Test
    void createsOrderFromSnapshotDecrementsStockAndClearsPaidCartLines() {
        pendingCheckout("cs_test_1", 1);
        // The price changes after checkout: the order must keep what Stripe charged.
        gloves.setPrice(new BigDecimal("1"));
        em.flush();

        Optional<Long> orderId = fulfillment.fulfill("cs_test_1", null);

        assertThat(orderId).isPresent();
        em.flush();
        em.clear();
        OrderEntity order = orders.findOwnedWithItems(orderId.get(), alice.getId()).orElseThrow();
        assertThat(order.getTotalPaise()).isEqualTo(2 * 49_900L + 99_900L);
        assertThat(order.getItems()).extracting(i -> i.getUnitPricePaise()).containsExactly(49_900L, 99_900L);
        assertThat(order.getShipping().getPostal()).isEqualTo("400001");
        assertThat(order.isNeedsAttention()).isFalse();
        assertThat(products.findById(gloves.getId()).orElseThrow().getQuantity()).isEqualTo(48);
        assertThat(products.findById(creatine.getId()).orElseThrow().getQuantity()).isEqualTo(2);
        assertThat(cartItems.findByUserId(alice.getId())).isEmpty();
        assertThat(pending.findByStripeSessionId("cs_test_1")).isEmpty();
        assertThat(processed.existsByStripeSessionId("cs_test_1")).isTrue();
    }

    @Test
    void secondFulfilForTheSameSessionReturnsTheSameOrderWithoutChangingStockAgain() {
        pendingCheckout("cs_test_1", 1);

        Long first = fulfillment.fulfill("cs_test_1", null).orElseThrow();   // e.g. confirm
        Long second = fulfillment.fulfill("cs_test_1", null).orElseThrow();  // e.g. webhook

        assertThat(second).isEqualTo(first);
        em.flush();
        em.clear();
        assertThat(orders.count()).isOne();
        assertThat(products.findById(gloves.getId()).orElseThrow().getQuantity()).isEqualTo(48);
    }

    @Test
    void shortStockGoesToZeroAndFlagsTheOrder() {
        pendingCheckout("cs_test_1", 5); // only 3 creatine left

        Long orderId = fulfillment.fulfill("cs_test_1", null).orElseThrow();

        em.flush();
        em.clear();
        assertThat(products.findById(creatine.getId()).orElseThrow().getQuantity()).isZero();
        assertThat(orders.findById(orderId).orElseThrow().isNeedsAttention()).isTrue();
    }

    @Test
    void deletedProductFlagsTheOrderButKeepsTheLine() {
        pendingCheckout("cs_test_1", 1);
        cartItems.deleteByProductId(creatine.getId());
        products.deleteById(creatine.getId());
        em.flush();

        Long orderId = fulfillment.fulfill("cs_test_1", null).orElseThrow();

        em.flush();
        em.clear();
        OrderEntity order = orders.findOwnedWithItems(orderId, alice.getId()).orElseThrow();
        assertThat(order.isNeedsAttention()).isTrue();
        assertThat(order.getItems()).hasSize(2);
    }

    @Test
    void sessionWithoutPendingCheckoutIsEmpty() {
        assertThat(fulfillment.fulfill("cs_test_unknown", null)).isEmpty();
        assertThat(orders.count()).isZero();
    }

    @Test
    void matchingStripeAmountAndCurrencyLeaveTheOrderClean() {
        pendingCheckout("cs_test_1", 1);

        Long orderId = fulfillment.fulfill("cs_test_1", new StripeCharge(2 * 49_900L + 99_900L, "inr")).orElseThrow();

        em.flush();
        em.clear();
        assertThat(orders.findById(orderId).orElseThrow().isNeedsAttention()).isFalse();
    }

    @Test
    void stripeAmountDifferentFromTheLinesFlagsTheOrderButStillCreatesIt() {
        pendingCheckout("cs_test_1", 1);

        Long orderId = fulfillment.fulfill("cs_test_1", new StripeCharge(100L, "inr")).orElseThrow();

        em.flush();
        em.clear();
        assertThat(orders.findById(orderId).orElseThrow().isNeedsAttention()).isTrue();
    }

    @Test
    void stripeCurrencyOtherThanInrFlagsTheOrder() {
        pendingCheckout("cs_test_1", 1);

        Long orderId = fulfillment.fulfill("cs_test_1", new StripeCharge(2 * 49_900L + 99_900L, "usd")).orElseThrow();

        em.flush();
        em.clear();
        assertThat(orders.findById(orderId).orElseThrow().isNeedsAttention()).isTrue();
    }
}
