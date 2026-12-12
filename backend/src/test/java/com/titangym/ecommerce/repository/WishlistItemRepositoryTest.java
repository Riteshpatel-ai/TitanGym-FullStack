package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.WishlistItemEntity;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs the wishlist mapping and queries against H2 in PostgreSQL mode. Self-contained: these properties override
 * the env-var placeholders in application.properties, so no DB_URL or other env vars are needed.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:wishlist_repo_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "debug=false"
})
class WishlistItemRepositoryTest {

    @Autowired
    private WishlistItemRepository repository;

    @Autowired
    private TestEntityManager em;

    private UserEntity alice;
    private UserEntity bob;
    private ProductEntity dumbbell;
    private ProductEntity kettlebell;
    private ProductEntity barbell;

    @BeforeEach
    void setUp() {
        alice = em.persist(new UserEntity("test-user-a", "not-a-real-hash", "test-user-a@example.test"));
        bob = em.persist(new UserEntity("test-user-b", "not-a-real-hash", "test-user-b@example.test"));
        dumbbell = em.persist(product("Test Dumbbell"));
        kettlebell = em.persist(product("Test Kettlebell"));
        barbell = em.persist(product("Test Barbell"));
        em.flush();
    }

    @Test
    void savingSameUserAndProductTwiceViolatesUniqueConstraint() {
        repository.saveAndFlush(new WishlistItemEntity(alice, dumbbell));

        assertThatThrownBy(() -> repository.saveAndFlush(new WishlistItemEntity(alice, dumbbell)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameProductMayBeSavedByDifferentUsers() {
        repository.saveAndFlush(new WishlistItemEntity(alice, dumbbell));
        repository.saveAndFlush(new WishlistItemEntity(bob, dumbbell));

        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    void findAllByUserIdNewestFirstOrdersByCreatedAtThenIdAndFetchesProduct() {
        WishlistItemEntity first = repository.saveAndFlush(new WishlistItemEntity(alice, dumbbell));
        WishlistItemEntity second = repository.saveAndFlush(new WishlistItemEntity(alice, kettlebell));
        WishlistItemEntity third = repository.saveAndFlush(new WishlistItemEntity(alice, barbell));
        repository.saveAndFlush(new WishlistItemEntity(bob, kettlebell));
        // created_at decides, not id: the first-inserted row is made the newest; the other two tie on time.
        setCreatedAt(first, "2026-12-12T12:00:00Z");
        setCreatedAt(second, "2026-12-10T10:00:00Z");
        setCreatedAt(third, "2026-12-10T10:00:00Z");
        em.clear();

        List<WishlistItemEntity> result = repository.findAllByUserIdNewestFirst(alice.getId());

        assertThat(result).extracting(WishlistItemEntity::getId)
                .containsExactly(first.getId(), third.getId(), second.getId());
        assertThat(result).allSatisfy(item -> {
            assertThat(Hibernate.isInitialized(item.getProduct())).isTrue();
            assertThat(item.getCreatedAt()).isNotNull();
        });
        assertThat(result.get(0).getProduct().getName()).isEqualTo("Test Dumbbell");
    }

    @Test
    void findByUserIdAndProductIdReturnsOnlyThatUsersRowWithProduct() {
        WishlistItemEntity aliceItem = repository.saveAndFlush(new WishlistItemEntity(alice, dumbbell));
        em.clear();

        Optional<WishlistItemEntity> found = repository.findByUserIdAndProductId(alice.getId(), dumbbell.getId());

        assertThat(found).hasValueSatisfying(item -> {
            assertThat(item.getId()).isEqualTo(aliceItem.getId());
            assertThat(Hibernate.isInitialized(item.getProduct())).isTrue();
            assertThat(item.getProduct().getId()).isEqualTo(dumbbell.getId());
        });
        assertThat(repository.findByUserIdAndProductId(bob.getId(), dumbbell.getId())).isEmpty();
        assertThat(repository.findByUserIdAndProductId(alice.getId(), kettlebell.getId())).isEmpty();
    }

    @Test
    void oneUsersRowsNeverAppearForAnotherUser() {
        repository.saveAndFlush(new WishlistItemEntity(alice, dumbbell));
        repository.saveAndFlush(new WishlistItemEntity(alice, kettlebell));
        repository.saveAndFlush(new WishlistItemEntity(bob, barbell));
        em.clear();

        assertThat(repository.findAllByUserIdNewestFirst(bob.getId()))
                .extracting(item -> item.getProduct().getId())
                .containsExactly(barbell.getId());
        assertThat(repository.findAllByUserIdNewestFirst(alice.getId()))
                .extracting(item -> item.getProduct().getId())
                .containsExactlyInAnyOrder(dumbbell.getId(), kettlebell.getId());
    }

    @Test
    void deleteByUserIdAndProductIdRemovesOnlyThatUsersRow() {
        repository.saveAndFlush(new WishlistItemEntity(alice, dumbbell));
        repository.saveAndFlush(new WishlistItemEntity(alice, kettlebell));
        repository.saveAndFlush(new WishlistItemEntity(bob, dumbbell));
        em.clear();

        int deleted = repository.deleteByUserIdAndProductId(alice.getId(), dumbbell.getId());
        int deletedAgain = repository.deleteByUserIdAndProductId(alice.getId(), dumbbell.getId());

        assertThat(deleted).isEqualTo(1);
        assertThat(deletedAgain).isZero();
        assertThat(repository.findByUserIdAndProductId(alice.getId(), dumbbell.getId())).isEmpty();
        assertThat(repository.findByUserIdAndProductId(alice.getId(), kettlebell.getId())).isPresent();
        assertThat(repository.findByUserIdAndProductId(bob.getId(), dumbbell.getId())).isPresent();
    }

    @Test
    void deleteByProductIdRemovesThatProductForEveryUserOnly() {
        repository.saveAndFlush(new WishlistItemEntity(alice, dumbbell));
        repository.saveAndFlush(new WishlistItemEntity(bob, dumbbell));
        repository.saveAndFlush(new WishlistItemEntity(alice, kettlebell));
        em.clear();

        int deleted = repository.deleteByProductId(dumbbell.getId());

        assertThat(deleted).isEqualTo(2);
        assertThat(repository.findAllByUserIdNewestFirst(alice.getId()))
                .extracting(item -> item.getProduct().getId())
                .containsExactly(kettlebell.getId());
        assertThat(repository.findAllByUserIdNewestFirst(bob.getId())).isEmpty();
    }

    private void setCreatedAt(WishlistItemEntity item, String instant) {
        // created_at is set by @CreationTimestamp and not updatable through the entity, so set it directly.
        em.getEntityManager()
                .createNativeQuery("update wishlist_items set created_at = ?1 where id = ?2")
                .setParameter(1, Timestamp.from(Instant.parse(instant)))
                .setParameter(2, item.getId())
                .executeUpdate();
    }

    private static ProductEntity product(String name) {
        return new ProductEntity(name, "Strength training gear", new BigDecimal("10.00"), "img.png", "equipment", 5);
    }
}
