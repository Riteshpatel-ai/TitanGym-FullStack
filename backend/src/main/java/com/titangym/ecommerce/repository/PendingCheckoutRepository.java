package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.model.PendingCheckoutEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface PendingCheckoutRepository extends JpaRepository<PendingCheckoutEntity, Long> {

    Optional<PendingCheckoutEntity> findByStripeSessionId(String stripeSessionId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from PendingCheckoutEntity p where p.createdAt < :cutoff")
    int deleteCreatedBefore(@Param("cutoff") Instant cutoff);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from PendingCheckoutEntity p where p.stripeSessionId = :stripeSessionId")
    int deleteByStripeSessionId(@Param("stripeSessionId") String stripeSessionId);
}
