package com.titangym.ecommerce.service;

import com.titangym.ecommerce.repository.PendingCheckoutRepository;
import com.titangym.ecommerce.repository.ProcessedCheckoutRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Keeps checkout bookkeeping short-lived (D3). {@code pending_checkout} holds a shipping address, so rows of
 * checkouts that never became orders are deleted after {@code app.checkout.retention} (default 7 days: long enough
 * for a late async-payment webhook to still find its row). Old {@code processed_checkout} rows go too. Logs counts only.
 */
@Service
public class CheckoutRetentionService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutRetentionService.class);

    private final PendingCheckoutRepository pendingCheckoutRepository;
    private final ProcessedCheckoutRepository processedCheckoutRepository;
    private final Clock clock;
    private final Duration retention;

    public CheckoutRetentionService(PendingCheckoutRepository pendingCheckoutRepository,
                                    ProcessedCheckoutRepository processedCheckoutRepository,
                                    Clock clock,
                                    @Value("${app.checkout.retention:P7D}") Duration retention) {
        this.pendingCheckoutRepository = pendingCheckoutRepository;
        this.processedCheckoutRepository = processedCheckoutRepository;
        this.clock = clock;
        this.retention = retention;
    }

    /** Hourly: deletes pending and processed checkout rows older than the retention period. */
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT5M")
    @Transactional
    public void purgeOldCheckouts() {
        Instant cutoff = clock.instant().minus(retention);
        int pending = pendingCheckoutRepository.deleteCreatedBefore(cutoff);
        int processed = processedCheckoutRepository.deleteProcessedBefore(cutoff);
        log.info("checkout_purge pendingDeleted={} processedDeleted={}", pending, processed);
    }

    /** Drops the pending row of a session Stripe reports as expired (never paid). Idempotent. */
    @Transactional
    public void discardPending(String stripeSessionId) {
        int deleted = pendingCheckoutRepository.deleteByStripeSessionId(stripeSessionId);
        log.info("checkout_expired pendingDeleted={}", deleted);
    }
}
