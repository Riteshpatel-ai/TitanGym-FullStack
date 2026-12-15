package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.model.ProcessedCheckoutEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface ProcessedCheckoutRepository extends JpaRepository<ProcessedCheckoutEntity, Long> {

    boolean existsByStripeSessionId(String stripeSessionId);

    /** processed_at is when the row was written, so it serves as the row's creation time. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ProcessedCheckoutEntity p where p.processedAt < :cutoff")
    int deleteProcessedBefore(@Param("cutoff") Instant cutoff);
}
