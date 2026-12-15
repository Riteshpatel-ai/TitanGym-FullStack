package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.dto.ProductDTO.CategoryCountDTO;
import com.titangym.ecommerce.model.OrderEntity;
import com.titangym.ecommerce.model.OrderItemEntity;
import com.titangym.ecommerce.model.OrderStatus;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.model.ProductReviewEntity;
import com.titangym.ecommerce.model.ShippingAddress;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.UserRole;
import com.titangym.ecommerce.model.WishlistItemEntity;
import com.titangym.ecommerce.service.ProductFilter;
import com.titangym.ecommerce.service.ProductSpecifications;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs the new queries (filters, sorts, aggregates, wishlist, orders, admin promotion) against in-memory H2.
 */
@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ShopRepositoriesTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    @Autowired
    private TestEntityManager em;
    @Autowired
    private ProductRepository products;
    @Autowired
    private ProductReviewRepository reviews;
    @Autowired
    private WishlistItemRepository wishlist;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private OrderItemRepository orderItems;
    @Autowired
    private UserRepository users;

    private UserEntity alice;
    private UserEntity bob;
    private ProductEntity mat;       // accessories 899
    private ProductEntity gloves;    // accessories 499
    private ProductEntity whey;      // supplements 2499
    private ProductEntity treadmill; // equipment 54999.50

    @BeforeEach
    void setUp() {
        alice = em.persist(new UserEntity("test-alice", "hashed", "alice@example.test"));
        bob = em.persist(new UserEntity("test-bob", "hashed", "bob@example.test"));
        mat = em.persist(new ProductEntity("Yoga Mat, 6 mm", "Non-slip mat", new BigDecimal("899"), "/mat.jpg", "accessories", 25));
        gloves = em.persist(new ProductEntity("Weightlifting Gloves", "Padded 100% grip", new BigDecimal("499"), "/g.jpg", "accessories", 50));
        whey = em.persist(new ProductEntity("Whey Protein", "Chocolate", new BigDecimal("2499"), "/w.jpg", "supplements", 40));
        treadmill = em.persist(new ProductEntity("Treadmill", "Folding", new BigDecimal("54999.50"), "/t.jpg", "equipment", 5));
        em.flush();
    }

    private List<Long> ids(Page<ProductEntity> page) {
        return page.getContent().stream().map(ProductEntity::getId).toList();
    }

    private Page<ProductEntity> find(ProductFilter filter) {
        return products.findAll(ProductSpecifications.matching(filter), PageRequest.of(0, 10, filter.sort().sort()));
    }

    @Test
    void filtersByCategoryCaseInsensitivelyAndPriceRange() {
        assertThat(ids(find(ProductFilter.of(null, "Accessories", null, null, null))))
                .containsExactly(mat.getId(), gloves.getId());
        assertThat(ids(find(ProductFilter.of(null, null, new BigDecimal("500"), new BigDecimal("2499"), "price_asc"))))
                .containsExactly(mat.getId(), whey.getId());
        assertThat(ids(find(ProductFilter.of(null, null, new BigDecimal("10000"), null, null))))
                .containsExactly(treadmill.getId());
    }

    @Test
    void searchCombinesWithFiltersAndTreatsLikeWildcardsLiterally() {
        assertThat(ids(find(ProductFilter.of("MAT", "accessories", null, new BigDecimal("999"), null))))
                .containsExactly(mat.getId());
        // "%" must match a literal percent sign, not everything.
        assertThat(ids(find(ProductFilter.of("100%", null, null, null, null)))).containsExactly(gloves.getId());
        assertThat(ids(find(ProductFilter.of("_", null, null, null, null)))).isEmpty();
    }

    @Test
    void sortsByPriceAndNewest() {
        assertThat(ids(find(ProductFilter.of(null, null, null, null, "price_desc"))))
                .containsExactly(treadmill.getId(), whey.getId(), mat.getId(), gloves.getId());
        assertThat(ids(find(ProductFilter.of(null, null, null, null, "newest"))))
                .containsExactly(treadmill.getId(), whey.getId(), gloves.getId(), mat.getId());
    }

    @Test
    void ratingSortPutsHighestAverageFirstAndUnratedLastWithCorrectCount() {
        em.persist(new ProductReviewEntity(gloves, alice, 5, null, NOW));
        em.persist(new ProductReviewEntity(gloves, bob, 4, null, NOW));
        em.persist(new ProductReviewEntity(whey, alice, 3, null, NOW));
        em.flush();

        Page<ProductEntity> page = products.findAll(
                ProductSpecifications.matching(ProductFilter.of(null, null, null, null, "rating")), PageRequest.of(0, 3));

        assertThat(ids(page)).containsExactly(gloves.getId(), whey.getId(), mat.getId());
        assertThat(page.getTotalElements()).isEqualTo(4);
    }

    @Test
    void categoriesAreDistinctWithCountsSortedByName() {
        assertThat(products.countByCategory()).containsExactly(
                new CategoryCountDTO("accessories", 2L),
                new CategoryCountDTO("equipment", 1L),
                new CategoryCountDTO("supplements", 1L));
    }

    @Test
    void ratingAggregatesForAPageAndPerStar() {
        em.persist(new ProductReviewEntity(gloves, alice, 5, "Great", NOW));
        em.persist(new ProductReviewEntity(gloves, bob, 4, null, NOW));
        em.flush();

        List<RatingSummary> summaries = reviews.summarize(List.of(gloves.getId(), mat.getId()));
        assertThat(summaries).singleElement().satisfies(s -> {
            assertThat(s.productId()).isEqualTo(gloves.getId());
            assertThat(s.average()).isEqualTo(4.5);
            assertThat(s.count()).isEqualTo(2L);
        });
        assertThat(reviews.countByRating(gloves.getId()))
                .containsExactlyInAnyOrder(new RatingBucket(5, 1L), new RatingBucket(4, 1L));
    }

    @Test
    void oneReviewPerUserAndProduct() {
        em.persist(new ProductReviewEntity(gloves, alice, 5, null, NOW));
        em.flush();

        assertThatThrownBy(() -> reviews.saveAndFlush(new ProductReviewEntity(gloves, alice, 1, null, NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void wishlistQueriesAreScopedToTheUser() {
        em.persist(new WishlistItemEntity(alice.getId(), mat, NOW));
        em.persist(new WishlistItemEntity(alice.getId(), whey, NOW.plusSeconds(5)));
        em.persist(new WishlistItemEntity(bob.getId(), gloves, NOW));
        em.flush();

        assertThat(wishlist.findByUserIdNewestFirst(alice.getId()))
                .extracting(w -> w.getProduct().getId()).containsExactly(whey.getId(), mat.getId());
        assertThat(wishlist.findSavedProductIds(alice.getId(), List.of(mat.getId(), gloves.getId())))
                .containsExactly(mat.getId());
        assertThat(wishlist.deleteByUserIdAndProductId(alice.getId(), gloves.getId())).isZero();
        assertThat(wishlist.deleteByUserIdAndProductId(alice.getId(), mat.getId())).isOne();
        assertThatThrownBy(() -> wishlist.saveAndFlush(new WishlistItemEntity(bob.getId(), gloves, NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private OrderEntity order(UserEntity user, String session, Instant at, ProductEntity... lines) {
        OrderEntity order = new OrderEntity(user.getId(), session, "INR",
                new ShippingAddress("Test Buyer", "+919876543210", "1 Test Street", "Testcity", "Teststate", "400001"), at);
        for (ProductEntity p : lines) {
            order.addItem(new OrderItemEntity(p.getId(), p.getName(), 49_900L, 2, p.getImageUrl()));
        }
        return em.persist(order);
    }

    @Test
    void ordersListNewestFirstAndDetailOnlyForOwner() {
        OrderEntity older = order(alice, "cs_test_1", NOW, gloves);
        OrderEntity newer = order(alice, "cs_test_2", NOW.plusSeconds(60), mat, whey);
        order(bob, "cs_test_3", NOW, gloves);
        em.flush();
        em.clear();

        Page<OrderEntity> page = orders.findPageByUserId(alice.getId(), PageRequest.of(0, 10));
        assertThat(page.getContent()).extracting(OrderEntity::getId).containsExactly(newer.getId(), older.getId());
        assertThat(orderItems.findByOrderIds(List.of(newer.getId()))).hasSize(2);
        assertThat(orders.findOwnedWithItems(newer.getId(), alice.getId()))
                .hasValueSatisfying(o -> assertThat(o.getItems()).hasSize(2));
        assertThat(orders.findOwnedWithItems(newer.getId(), bob.getId())).isEmpty();
        assertThat(newer.getTotalPaise()).isEqualTo(2 * 2 * 49_900L);
    }

    @Test
    void orderPerStripeSessionIsUnique() {
        order(alice, "cs_test_1", NOW, gloves);
        em.flush();

        assertThatThrownBy(() -> orders.saveAndFlush(new OrderEntity(alice.getId(), "cs_test_1", "INR", null, NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void buyerCheckFindsOnlyPaidOrdersOfThatUserWithTheProduct() {
        order(alice, "cs_test_1", NOW, gloves);
        em.flush();

        assertThat(orders.hasOrderedProduct(alice.getId(), gloves.getId(), OrderStatus.PAID)).isTrue();
        assertThat(orders.hasOrderedProduct(alice.getId(), mat.getId(), OrderStatus.PAID)).isFalse();
        assertThat(orders.hasOrderedProduct(bob.getId(), gloves.getId(), OrderStatus.PAID)).isFalse();
    }

    @Test
    void promoteToAdminIsIdempotentAndLeavesOthersAlone() {
        em.getEntityManager().createNativeQuery("update users set role = null where id = :id")
                .setParameter("id", bob.getId()).executeUpdate();

        assertThat(users.promoteToAdmin(List.of("test-alice", "test-nobody"))).isOne();
        assertThat(users.promoteToAdmin(List.of("test-alice"))).isZero();

        assertThat(users.findById(alice.getId()).orElseThrow().getRole()).isEqualTo(UserRole.ADMIN);
        // A row from before roles existed (null) reads as USER.
        assertThat(users.findById(bob.getId()).orElseThrow().getRole()).isEqualTo(UserRole.USER);
    }

    @Test
    void stockRowLockQueryRuns() {
        assertThat(products.findByIdForUpdate(mat.getId())).map(ProductEntity::getQuantity).contains(25);
    }
}
