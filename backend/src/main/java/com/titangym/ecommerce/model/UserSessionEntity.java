package com.titangym.ecommerce.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * One login (device) of a user. Only SHA-256 hashes of refresh tokens are stored, never the tokens themselves.
 */
@Entity
@Table(name = "user_session", indexes = {
        @Index(name = "idx_user_session_user_id", columnList = "user_id"),
        @Index(name = "uq_user_session_refresh_token_hash", columnList = "refresh_token_hash", unique = true),
        @Index(name = "idx_user_session_previous_hash", columnList = "previous_refresh_token_hash")
})
public class UserSessionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "refresh_token_hash", nullable = false, length = 64)
    private String refreshTokenHash;

    /** The hash before the last rotation; presenting it again signals a stolen token. */
    @Column(name = "previous_refresh_token_hash", length = 64)
    private String previousRefreshTokenHash;

    /** When the refresh token was last rotated; bounds the grace window for a retry with the previous token. */
    @Column(name = "refresh_rotated_at")
    private Instant refreshRotatedAt;

    @Column(name = "device_label", nullable = false, length = 120)
    private String deviceLabel;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_used_at", nullable = false)
    private Instant lastUsedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected UserSessionEntity() {
    }

    public UserSessionEntity(UserEntity user, String refreshTokenHash, String deviceLabel,
                             Instant createdAt, Instant expiresAt) {
        this.user = user;
        this.refreshTokenHash = refreshTokenHash;
        this.deviceLabel = deviceLabel;
        this.createdAt = createdAt;
        this.lastUsedAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public boolean isActive(Instant now) {
        return revokedAt == null && expiresAt.isAfter(now);
    }

    public void rotate(String newRefreshTokenHash, Instant now) {
        this.previousRefreshTokenHash = this.refreshTokenHash;
        this.refreshTokenHash = newRefreshTokenHash;
        this.refreshRotatedAt = now;
        this.lastUsedAt = now;
    }

    public void revoke(Instant now) {
        if (revokedAt == null) {
            revokedAt = now;
        }
    }

    public UUID getId() {
        return id;
    }

    public UserEntity getUser() {
        return user;
    }

    public String getRefreshTokenHash() {
        return refreshTokenHash;
    }

    public String getPreviousRefreshTokenHash() {
        return previousRefreshTokenHash;
    }

    public Instant getRefreshRotatedAt() {
        return refreshRotatedAt;
    }

    public String getDeviceLabel() {
        return deviceLabel;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastUsedAt() {
        return lastUsedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }
}
