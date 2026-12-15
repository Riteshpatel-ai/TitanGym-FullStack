package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.model.UserSessionEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserSessionRepository extends JpaRepository<UserSessionEntity, UUID> {

    /** Row-locked, so two concurrent refreshes with the same token cannot both rotate it. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UserSessionEntity> findByRefreshTokenHash(String refreshTokenHash);

    /** Row-locked as well: a grace-window retry rotates the session again. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UserSessionEntity> findByPreviousRefreshTokenHash(String previousRefreshTokenHash);

    @Query("select s from UserSessionEntity s join fetch s.user "
            + "where s.id = :id and s.revokedAt is null and s.expiresAt > :now")
    Optional<UserSessionEntity> findActiveWithUser(@Param("id") UUID id, @Param("now") Instant now);

    @Query("select s from UserSessionEntity s where s.user.id = :userId "
            + "and s.revokedAt is null and s.expiresAt > :now order by s.lastUsedAt desc")
    List<UserSessionEntity> findActiveByUserId(@Param("userId") Long userId, @Param("now") Instant now);

    @Modifying
    @Query("update UserSessionEntity s set s.lastUsedAt = :now where s.id = :id")
    int touch(@Param("id") UUID id, @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update UserSessionEntity s set s.revokedAt = :now where s.id = :id and s.user.id = :userId "
            + "and s.revokedAt is null and s.expiresAt > :now")
    int revokeOwned(@Param("id") UUID id, @Param("userId") Long userId, @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update UserSessionEntity s set s.revokedAt = :now where s.user.id = :userId "
            + "and s.id <> :keepId and s.revokedAt is null")
    int revokeAllExcept(@Param("userId") Long userId, @Param("keepId") UUID keepId, @Param("now") Instant now);

    /** Deletes sessions that expired or were revoked before the cutoff. */
    @Modifying
    @Query("delete from UserSessionEntity s where s.expiresAt < :cutoff or s.revokedAt < :cutoff")
    int deleteEndedBefore(@Param("cutoff") Instant cutoff);
}
