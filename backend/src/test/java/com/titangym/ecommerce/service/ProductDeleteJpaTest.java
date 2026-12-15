package com.titangym.ecommerce.service;

import com.titangym.ecommerce.mapper.ProductMapper;
import com.titangym.ecommerce.model.CartItemEntity;
import com.titangym.ecommerce.model.OrderEntity;
import com.titangym.ecommerce.model.OrderItemEntity;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.model.ProductReviewEntity;
import com.titangym.ecommerce.model.ShippingAddress;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.WishlistItemEntity;
import com.titangym.ecommerce.repository.CartItemRepository;
import com.titangym.ecommerce.repository.OrderItemRepository;
import com.titangym.ecommerce.repository.ProductRepository;
import com.titangym.ecommerce.repository.ProductReviewRepository;
import com.titangym.ecommerce.repository.WishlistItemRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Wishlist FR-007 against real foreign keys (H2): a product that sits in a cart, a wishlist and has a review can be
 * deleted; those rows go with it, other products' rows stay, and paid orders (snapshots) are kept.
 */
@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Import({ProductService.class, ProductMapper.class, ProductEnricher.class})
class ProductDeleteJpaTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    @Autowired
    private TestEntityManager em;
    @Autowired
    private ProductService productService;
    @Autowired
    private ProductRepository products;
    @Autowired
    private CartItemRepository cart;
    @Autowired
    private WishlistItemRepository wishlist;
    @Autowired
    private ProductReviewRepository reviews;
    @Autowired
    private OrderItemRepository orderItems;

    @Test
    void deletingAProductRemovesItsCartWishlistAndReviewRowsButKeepsOrders() {
        UserEntity user = em.persist(new UserEntity("test-buyer", "hashed", "buyer@example.test"));
        ProductEntity gone = em.persist(new ProductEntity("Test Gloves", "Padded", new BigDecimal("499"), "/g.jpg", "accessories", 5));
        ProductEntity kept = em.persist(new ProductEntity("Test Mat", "Non-slip", new BigDecimal("899"), "/m.jpg", "accessories", 5));
        em.persist(new CartItemEntity(user, gone, 1));
        em.persist(new CartItemEntity(user, kept, 1));
        em.persist(new WishlistItemEntity(user.getId(), gone, NOW));
        em.persist(new WishlistItemEntity(user.getId(), kept, NOW));
        em.persist(new ProductReviewEntity(gone, user, 5, null, NOW));
        OrderEntity order = new OrderEntity(user.getId(), "cs_test_delete", "INR",
                new ShippingAddress("Test Buyer", "+910000000000", "1 Test Street", "Testcity", "Teststate", "400001"), NOW);
        order.addItem(new OrderItemEntity(gone.getId(), gone.getName(), 49_900L, 1, gone.getImageUrl()));
        em.persist(order);
        em.flush();
        em.clear();

        productService.deleteProduct(gone.getId());
        em.flush();
        em.clear();

        assertThat(products.findById(gone.getId())).isEmpty();
        assertThat(cart.findByUserId(user.getId())).extracting(c -> c.getProduct().getId()).containsExactly(kept.getId());
        assertThat(wishlist.findByUserIdNewestFirst(user.getId())).extracting(w -> w.getProduct().getId())
                .containsExactly(kept.getId());
        assertThat(reviews.count()).isZero();
        assertThat(orderItems.count()).isEqualTo(1);
    }
}
