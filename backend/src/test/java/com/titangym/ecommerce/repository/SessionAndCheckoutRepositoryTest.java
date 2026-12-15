package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.model.CartItemEntity;
import com.titangym.ecommerce.model.ProcessedCheckoutEntity;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.UserSessionEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs the real JPQL against an in-memory H2 database (test scope only), never a real database.
 */
@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class SessionAndCheckoutRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    @Autowired
    private TestEntityManager em;

    @Autowired
    private UserSessionRepository sessions;

    @Autowired
    private ProcessedCheckoutRepository processed;

    @Autowired
    private CartItemRepository cartItems;

    private UserEntity alice;
    private UserEntity bob;

    @BeforeEach
    void setUp() {
        alice = em.persist(new UserEntity("test-alice", "hashed", "alice@example.test"));
        bob = em.persist(new UserEntity("test-bob", "hashed", "bob@example.test"));
    }

    private UserSessionEntity session(UserEntity user, String hash, Instant expiresAt) {
        return em.persist(new UserSessionEntity(user, hash, "Chrome on Windows", NOW.minus(Duration.ofDays(1)), expiresAt));
    }

    private static String hash(char c) {
        return String.valueOf(c).repeat(64);
    }

    @Test
    void findsSessionsByCurrentAndPreviousHash() {
        UserSessionEntity s = session(alice, hash('a'), NOW.plus(Duration.ofDays(1)));
        s.rotate(hash('b'), NOW);
        em.flush();
        em.clear();

        assertThat(sessions.findByRefreshTokenHash(hash('b'))).map(UserSessionEntity::getId).contains(s.getId());
        assertThat(sessions.findByRefreshTokenHash(hash('a'))).isEmpty();
        assertThat(sessions.findByPreviousRefreshTokenHash(hash('a'))).map(UserSessionEntity::getId).contains(s.getId());
    }

    @Test
    void refreshTokenHashIsUnique() {
        session(alice, hash('a'), NOW.plus(Duration.ofDays(1)));
        em.flush();

        assertThatThrownBy(() -> sessions.saveAndFlush(
                new UserSessionEntity(bob, hash('a'), "Firefox on Linux", NOW, NOW.plus(Duration.ofDays(1)))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findActiveWithUserSkipsRevokedAndExpiredSessions() {
        UserSessionEntity active = session(alice, hash('a'), NOW.plus(Duration.ofDays(1)));
        UserSessionEntity expired = session(alice, hash('b'), NOW.minusSeconds(1));
        UserSessionEntity revoked = session(alice, hash('c'), NOW.plus(Duration.ofDays(1)));
        revoked.revoke(NOW.minusSeconds(5));
        em.flush();
        em.clear();

        assertThat(sessions.findActiveWithUser(active.getId(), NOW))
                .map(s -> s.getUser().getUsername()).contains("test-alice");
        assertThat(sessions.findActiveWithUser(expired.getId(), NOW)).isEmpty();
        assertThat(sessions.findActiveWithUser(revoked.getId(), NOW)).isEmpty();
    }

    @Test
    void listsOnlyTheUsersActiveSessionsMostRecentFirst() {
        UserSessionEntity older = session(alice, hash('a'), NOW.plus(Duration.ofDays(1)));
        UserSessionEntity newer = session(alice, hash('b'), NOW.plus(Duration.ofDays(1)));
        session(bob, hash('c'), NOW.plus(Duration.ofDays(1)));
        em.flush();
        sessions.touch(newer.getId(), NOW);
        em.clear();

        assertThat(sessions.findActiveByUserId(alice.getId(), NOW))
                .extracting(UserSessionEntity::getId).containsExactly(newer.getId(), older.getId());
    }

    @Test
    void revokeOwnedIgnoresAnotherUsersSession() {
        UserSessionEntity bobs = session(bob, hash('a'), NOW.plus(Duration.ofDays(1)));
        em.flush();

        assertThat(sessions.revokeOwned(bobs.getId(), alice.getId(), NOW)).isZero();
        assertThat(sessions.revokeOwned(bobs.getId(), bob.getId(), NOW)).isOne();
        assertThat(sessions.revokeOwned(bobs.getId(), bob.getId(), NOW)).isZero();
        assertThat(sessions.revokeOwned(UUID.randomUUID(), bob.getId(), NOW)).isZero();
    }

    @Test
    void revokeAllExceptKeepsTheCurrentSessionAndOtherUsers() {
        UserSessionEntity current = session(alice, hash('a'), NOW.plus(Duration.ofDays(1)));
        UserSessionEntity other = session(alice, hash('b'), NOW.plus(Duration.ofDays(1)));
        UserSessionEntity bobs = session(bob, hash('c'), NOW.plus(Duration.ofDays(1)));
        em.flush();

        assertThat(sessions.revokeAllExcept(alice.getId(), current.getId(), NOW)).isOne();

        assertThat(sessions.findById(current.getId()).orElseThrow().getRevokedAt()).isNull();
        assertThat(sessions.findById(other.getId()).orElseThrow().getRevokedAt()).isNotNull();
        assertThat(sessions.findById(bobs.getId()).orElseThrow().getRevokedAt()).isNull();
    }

    @Test
    void deleteEndedBeforeRemovesOnlyLongEndedSessions() {
        Instant cutoff = NOW.minus(Duration.ofDays(7));
        UserSessionEntity active = session(alice, hash('a'), NOW.plus(Duration.ofDays(1)));
        UserSessionEntity longExpired = session(alice, hash('b'), cutoff.minusSeconds(1));
        UserSessionEntity recentlyExpired = session(alice, hash('c'), NOW.minus(Duration.ofDays(1)));
        UserSessionEntity longRevoked = session(alice, hash('d'), NOW.plus(Duration.ofDays(1)));
        longRevoked.revoke(cutoff.minusSeconds(1));
        em.flush();

        assertThat(sessions.deleteEndedBefore(cutoff)).isEqualTo(2);
        em.clear();
        assertThat(sessions.findAll()).extracting(UserSessionEntity::getId)
                .containsExactlyInAnyOrder(active.getId(), recentlyExpired.getId());
        assertThat(longExpired.getId()).isNotNull();
    }

    @Test
    void processedCheckoutSessionIdIsUnique() {
        processed.saveAndFlush(new ProcessedCheckoutEntity("cs_test_1", alice.getId(), NOW));

        assertThat(processed.existsByStripeSessionId("cs_test_1")).isTrue();
        assertThat(processed.existsByStripeSessionId("cs_test_2")).isFalse();
        assertThatThrownBy(() -> processed.saveAndFlush(new ProcessedCheckoutEntity("cs_test_1", alice.getId(), NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void cartBulkQueriesDeleteOrReduceOnlyTheOwnersLine() {
        ProductEntity product = em.persist(new ProductEntity("Test Dumbbell", "desc", new BigDecimal("999.00"),
                "/img.jpg", "equipment", 50));
        CartItemEntity alicesTwo = em.persist(new CartItemEntity(alice, product, 2));
        CartItemEntity alicesFive = em.persist(new CartItemEntity(alice, product, 5));
        CartItemEntity bobsOne = em.persist(new CartItemEntity(bob, product, 1));
        em.flush();

        // Paid in full: deleted; not paid in full: untouched by the delete.
        assertThat(cartItems.deleteOwnedLineIfPaidInFull(alicesTwo.getId(), alice.getId(), 2)).isOne();
        assertThat(cartItems.deleteOwnedLineIfPaidInFull(alicesFive.getId(), alice.getId(), 3)).isZero();
        // Partly paid: reduced.
        assertThat(cartItems.reduceOwnedLineQuantity(alicesFive.getId(), alice.getId(), 3)).isOne();
        // Another user's line is never touched.
        assertThat(cartItems.deleteOwnedLineIfPaidInFull(bobsOne.getId(), alice.getId(), 5)).isZero();
        assertThat(cartItems.reduceOwnedLineQuantity(bobsOne.getId(), alice.getId(), 0)).isZero();

        assertThat(cartItems.findById(alicesTwo.getId())).isEmpty();
        assertThat(cartItems.findById(alicesFive.getId()).orElseThrow().getQuantity()).isEqualTo(2);
        assertThat(cartItems.findById(bobsOne.getId()).orElseThrow().getQuantity()).isEqualTo(1);
    }

    @Test
    void instantsSurviveARoundTrip() {
        Instant expires = NOW.plus(Duration.ofDays(30)).truncatedTo(ChronoUnit.MICROS);
        UserSessionEntity s = session(alice, hash('a'), expires);
        em.flush();
        em.clear();

        assertThat(sessions.findById(s.getId()).orElseThrow().getExpiresAt()).isEqualTo(expires);
    }
}
