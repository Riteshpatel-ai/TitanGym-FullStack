package com.titangym.ecommerce.service;

import com.titangym.ecommerce.dto.ProductDTO.CategoryCountDTO;
import com.titangym.ecommerce.dto.ProductDTO.ProductResponseDTO;
import com.titangym.ecommerce.mapper.ProductMapper;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.repository.CartItemRepository;
import com.titangym.ecommerce.repository.ProductRepository;
import com.titangym.ecommerce.repository.ProductReviewRepository;
import com.titangym.ecommerce.repository.WishlistItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gym-only catalogue (owner decision, restores origin/main's GymCatalogPolicy rule on the specification listing):
 * non-gym products are hidden from the list, search and category counts while {@code app.catalog.gym-only} is on,
 * but stay reachable by id so existing carts, orders and wishlists keep working.
 */
@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class GymOnlyCatalogJpaTest {

    @Autowired
    private TestEntityManager em;
    @Autowired
    private ProductRepository products;
    @Autowired
    private CartItemRepository cart;
    @Autowired
    private WishlistItemRepository wishlist;
    @Autowired
    private ProductReviewRepository reviews;

    private ProductEntity laptop;
    private ProductEntity whey;

    @BeforeEach
    void setUp() {
        laptop = em.persist(new ProductEntity("Laptop", "15-inch screen", new BigDecimal("54999"), "/l.jpg", "electronics", 3));
        em.persist(new ProductEntity("Headphones", "Wireless sound", new BigDecimal("1999"), "/h.jpg", "electronics", 3));
        whey = em.persist(new ProductEntity("Whey Protein", "Chocolate", new BigDecimal("2499"), "/w.jpg", "supplements", 40));
        em.persist(new ProductEntity("Yoga Mat, 6 mm", "Non-slip", new BigDecimal("899"), "/m.jpg", "accessories", 25));
        em.persist(new ProductEntity("Treadmill", "Folding", new BigDecimal("54999.50"), "/t.jpg", "equipment", 5));
        em.flush();
    }

    private ProductService service(boolean gymOnly) {
        return new ProductService(products, cart, new ProductMapper(), new ProductEnricher(reviews, wishlist),
                wishlist, reviews, gymOnly);
    }

    @SuppressWarnings("unchecked")
    private static List<String> names(Map<String, Object> page) {
        return ((List<ProductResponseDTO>) page.get("products")).stream().map(ProductResponseDTO::getName).toList();
    }

    private static ProductFilter filter(String search, String sort) {
        return ProductFilter.of(search, null, null, null, sort);
    }

    @Test
    void nonGymProductsAreHiddenFromTheListAndGymProductsAreShown() {
        Map<String, Object> page = service(true).getAllProducts(0, 20, filter(null, null), null);

        assertThat(names(page)).containsExactlyInAnyOrder("Whey Protein", "Yoga Mat, 6 mm", "Treadmill");
        assertThat(page.get("totalItems")).isEqualTo(3L);
    }

    @Test
    void searchNeverReturnsAHiddenProduct() {
        assertThat(names(service(true).getAllProducts(0, 20, filter("laptop", null), null))).isEmpty();
        assertThat(names(service(true).getAllProducts(0, 20, filter("whey", null), null))).containsExactly("Whey Protein");
    }

    @Test
    void categoryCountsMatchTheVisibleList() {
        assertThat(service(true).getCategories()).containsExactly(
                new CategoryCountDTO("accessories", 1L),
                new CategoryCountDTO("equipment", 1L),
                new CategoryCountDTO("supplements", 1L));
    }

    @Test
    void flagOffShowsEverything() {
        ProductService all = service(false);

        assertThat(names(all.getAllProducts(0, 20, filter(null, null), null))).hasSize(5).contains("Laptop");
        assertThat(all.getCategories()).contains(new CategoryCountDTO("electronics", 2L));
    }

    @Test
    void sortAndPagingWorkOnTheGymOnlyList() {
        Map<String, Object> first = service(true).getAllProducts(0, 2, filter(null, "price_desc"), null);
        Map<String, Object> second = service(true).getAllProducts(1, 2, filter(null, "price_desc"), null);

        assertThat(names(first)).containsExactly("Treadmill", "Whey Protein");
        assertThat(names(second)).containsExactly("Yoga Mat, 6 mm");
        assertThat(first.get("totalPages")).isEqualTo(2);
        assertThat(first.get("totalItems")).isEqualTo(3L);
    }

    @Test
    void aHiddenProductIsStillReachableById() {
        assertThat(service(true).getProductById(laptop.getId(), null).getName()).isEqualTo("Laptop");
        assertThat(service(true).getProductById(whey.getId(), null).getName()).isEqualTo("Whey Protein");
    }
}
