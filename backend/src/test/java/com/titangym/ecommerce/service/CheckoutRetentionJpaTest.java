package com.titangym.ecommerce.service;

import com.titangym.ecommerce.model.PendingCheckoutEntity;
import com.titangym.ecommerce.model.ProcessedCheckoutEntity;
import com.titangym.ecommerce.repository.PendingCheckoutRepository;
import com.titangym.ecommerce.repository.ProcessedCheckoutRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/** Purge of old checkout bookkeeping (D3) on in-memory H2. */
@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.checkout.retention=P7D"
})
@Import({CheckoutRetentionService.class, CheckoutRetentionJpaTest.FixedClock.class})
class CheckoutRetentionJpaTest {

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
    private CheckoutRetentionService retention;
    @Autowired
    private PendingCheckoutRepository pending;
    @Autowired
    private ProcessedCheckoutRepository processed;

    private void pendingRow(String sessionId, Instant createdAt) {
        em.persist(new PendingCheckoutEntity(sessionId, 7L, "[]", null, createdAt));
    }

    @Test
    void purgeKeepsSixDayOldRowsAndDeletesEightDayOldRows() {
        pendingRow("cs_test_six", NOW.minus(Duration.ofDays(6)));
        pendingRow("cs_test_eight", NOW.minus(Duration.ofDays(8)));
        em.persist(new ProcessedCheckoutEntity("cs_test_six", 7L, NOW.minus(Duration.ofDays(6))));
        em.persist(new ProcessedCheckoutEntity("cs_test_eight", 7L, NOW.minus(Duration.ofDays(8))));
        em.flush();

        retention.purgeOldCheckouts();

        assertThat(pending.findByStripeSessionId("cs_test_six")).isPresent();
        assertThat(pending.findByStripeSessionId("cs_test_eight")).isEmpty();
        assertThat(processed.existsByStripeSessionId("cs_test_six")).isTrue();
        assertThat(processed.existsByStripeSessionId("cs_test_eight")).isFalse();
    }

    @Test
    void expiredSessionLosesItsPendingRowAndRepeatingIsHarmless() {
        pendingRow("cs_test_expired", NOW);
        pendingRow("cs_test_other", NOW);
        em.flush();

        retention.discardPending("cs_test_expired");
        retention.discardPending("cs_test_expired");

        assertThat(pending.findByStripeSessionId("cs_test_expired")).isEmpty();
        assertThat(pending.findByStripeSessionId("cs_test_other")).isPresent();
    }

    @Test
    void purgeRunsHourly() throws Exception {
        Scheduled scheduled = CheckoutRetentionService.class.getMethod("purgeOldCheckouts")
                .getAnnotation(Scheduled.class);

        assertThat(Duration.parse(scheduled.fixedDelayString())).isEqualTo(Duration.ofHours(1));
    }
}
