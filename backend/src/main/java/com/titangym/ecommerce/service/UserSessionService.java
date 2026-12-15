package com.titangym.ecommerce.service;

import com.titangym.ecommerce.config.AuthProperties;
import com.titangym.ecommerce.dto.AuthDTO.SessionResponse;
import com.titangym.ecommerce.exception.NotFoundException;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.UserSessionEntity;
import com.titangym.ecommerce.repository.UserSessionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Server-side login sessions: one per login, holding the hash of a rotating refresh token. Ending a session
 * also ends its access tokens, because JwtFilter checks the session on every request.
 */
@Service
public class UserSessionService {

    private static final Logger log = LoggerFactory.getLogger(UserSessionService.class);
    private static final Duration TOUCH_INTERVAL = Duration.ofMinutes(1);
    private static final Duration CLEANUP_RETENTION = Duration.ofDays(7);
    /** Real tokens are 43 characters; anything far longer is not ours and is not hashed. */
    private static final int MAX_REFRESH_TOKEN_LENGTH = 100;

    private final UserSessionRepository repository;
    private final JWTService jwtService;
    private final AuthProperties properties;
    private final Clock clock;

    public UserSessionService(UserSessionRepository repository, JWTService jwtService,
                              AuthProperties properties, Clock clock) {
        this.repository = repository;
        this.jwtService = jwtService;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public SessionTokens startSession(UserEntity user, String userAgent) {
        Instant now = clock.instant();
        String refreshToken = RefreshTokens.generate();
        UserSessionEntity session = repository.save(new UserSessionEntity(user, RefreshTokens.hash(refreshToken),
                DeviceLabels.fromUserAgent(userAgent), now, now.plus(properties.refreshTtl())));
        log.info("session_started sessionId={} userId={}", session.getId(), user.getId());
        return tokensFor(session, refreshToken, now);
    }

    /**
     * Rotates the refresh token. Presenting the previous token within {@code app.auth.reuse-grace} of the last
     * rotation is a benign retry (two tabs refreshing with the same cookie) and rotates again. Presenting it
     * later revokes the session, since only a copy (theft) or a replay can do that.
     *
     * @return new tokens, or empty when the caller must sign in again
     */
    @Transactional
    public Optional<SessionTokens> refresh(String rawRefreshToken) {
        if (!looksLikeToken(rawRefreshToken)) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        String hash = RefreshTokens.hash(rawRefreshToken);

        Optional<UserSessionEntity> current = repository.findByRefreshTokenHash(hash);
        if (current.isPresent()) {
            UserSessionEntity session = current.get();
            if (!session.isActive(now)) {
                return Optional.empty();
            }
            String newToken = RefreshTokens.generate();
            session.rotate(RefreshTokens.hash(newToken), now);
            return Optional.of(tokensFor(session, newToken, now));
        }

        Optional<UserSessionEntity> previous = repository.findByPreviousRefreshTokenHash(hash);
        if (previous.isEmpty() || !previous.get().isActive(now)) {
            return Optional.empty();
        }
        UserSessionEntity session = previous.get();
        if (withinReuseGrace(session, now)) {
            String newToken = RefreshTokens.generate();
            session.rotate(RefreshTokens.hash(newToken), now);
            return Optional.of(tokensFor(session, newToken, now));
        }
        session.revoke(now);
        log.warn("refresh_token_reuse_revoked_session sessionId={} userId={}",
                session.getId(), session.getUser().getId());
        return Optional.empty();
    }

    /** Revokes the session the refresh cookie belongs to; unknown or missing cookies are ignored. */
    @Transactional
    public void logout(String rawRefreshToken) {
        if (!looksLikeToken(rawRefreshToken)) {
            return;
        }
        String hash = RefreshTokens.hash(rawRefreshToken);
        // Also match the previous hash: a logout racing a rotation (e.g. another tab) must still end the session.
        repository.findByRefreshTokenHash(hash)
                .or(() -> repository.findByPreviousRefreshTokenHash(hash))
                .ifPresent(session -> session.revoke(clock.instant()));
    }

    /**
     * The session's user, if the session is active and belongs to {@code username}. Records use at most once
     * a minute, so a busy client does not cause a write per request.
     */
    @Transactional
    public Optional<UserEntity> findActiveUser(UUID sessionId, String username) {
        Instant now = clock.instant();
        Optional<UserSessionEntity> found = repository.findActiveWithUser(sessionId, now)
                .filter(session -> session.getUser().getUsername().equals(username));
        found.filter(session -> session.getLastUsedAt().isBefore(now.minus(TOUCH_INTERVAL)))
                .ifPresent(session -> repository.touch(session.getId(), now));
        return found.map(UserSessionEntity::getUser);
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> listActive(Long userId, UUID currentSessionId) {
        return repository.findActiveByUserId(userId, clock.instant()).stream()
                .map(s -> new SessionResponse(s.getId(), s.getDeviceLabel(), s.getCreatedAt(), s.getLastUsedAt(),
                        s.getId().equals(currentSessionId)))
                .toList();
    }

    /** Ends one of the caller's sessions; another user's (or an ended) session is reported as not found. */
    @Transactional
    public void revoke(Long userId, UUID sessionId) {
        if (repository.revokeOwned(sessionId, userId, clock.instant()) == 0) {
            throw new NotFoundException("Session not found.");
        }
    }

    /** Ends every session of the caller except the current one. */
    @Transactional
    public void revokeOthers(Long userId, UUID currentSessionId) {
        repository.revokeAllExcept(userId, currentSessionId, clock.instant());
    }

    /** Daily at 03:30 server time: removes sessions that expired or were revoked more than 7 days ago. */
    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void deleteStaleSessions() {
        int deleted = repository.deleteEndedBefore(clock.instant().minus(CLEANUP_RETENTION));
        log.info("stale_sessions_deleted count={}", deleted);
    }

    private SessionTokens tokensFor(UserSessionEntity session, String refreshToken, Instant now) {
        String accessToken = jwtService.createAccessToken(session.getUser().getUsername(), session.getId());
        return new SessionTokens(accessToken, properties.accessTtl().toSeconds(), refreshToken,
                Duration.between(now, session.getExpiresAt()));
    }

    private boolean withinReuseGrace(UserSessionEntity session, Instant now) {
        Instant rotatedAt = session.getRefreshRotatedAt();
        return rotatedAt != null && !now.isAfter(rotatedAt.plus(properties.reuseGrace()));
    }

    private static boolean looksLikeToken(String raw) {
        return raw != null && !raw.isBlank() && raw.length() <= MAX_REFRESH_TOKEN_LENGTH;
    }
}
