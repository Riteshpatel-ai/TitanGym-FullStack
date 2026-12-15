package com.titangym.ecommerce.service;

import com.titangym.ecommerce.config.AuthProperties;
import com.titangym.ecommerce.dto.AuthDTO.SessionResponse;
import com.titangym.ecommerce.exception.NotFoundException;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.UserSessionEntity;
import com.titangym.ecommerce.repository.UserSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserSessionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");
    private static final UUID SID = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID OTHER_SID = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final AuthProperties PROPS = new AuthProperties(Duration.ofMinutes(15), Duration.ofDays(30), true, "Lax", Duration.ofSeconds(20));

    @Mock
    private UserSessionRepository repository;

    @Mock
    private JWTService jwtService;

    private UserSessionService service;
    private UserEntity user;

    @BeforeEach
    void setUp() {
        service = new UserSessionService(repository, jwtService, PROPS, Clock.fixed(NOW, ZoneOffset.UTC));
        user = new UserEntity(7L, "testuser", "hashed", "t@example.com");
    }

    private UserSessionEntity session(UUID id, String rawToken, Instant expiresAt) {
        UserSessionEntity s = new UserSessionEntity(user, RefreshTokens.hash(rawToken), "Chrome on Windows",
                NOW.minus(Duration.ofDays(1)), expiresAt);
        ReflectionTestUtils.setField(s, "id", id);
        return s;
    }

    @Test
    void startSessionStoresOnlyTheHashAndReturnsTokens() {
        when(repository.save(any(UserSessionEntity.class))).thenAnswer(inv -> {
            UserSessionEntity s = inv.getArgument(0);
            ReflectionTestUtils.setField(s, "id", SID);
            return s;
        });
        when(jwtService.createAccessToken("testuser", SID)).thenReturn("access-1");

        SessionTokens tokens = service.startSession(user,
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0 Safari/537.36");

        ArgumentCaptor<UserSessionEntity> saved = ArgumentCaptor.forClass(UserSessionEntity.class);
        verify(repository).save(saved.capture());
        UserSessionEntity s = saved.getValue();
        assertThat(s.getRefreshTokenHash()).isEqualTo(RefreshTokens.hash(tokens.refreshToken()))
                .isNotEqualTo(tokens.refreshToken()).hasSize(64);
        assertThat(s.getDeviceLabel()).isEqualTo("Chrome on Windows");
        assertThat(s.getCreatedAt()).isEqualTo(NOW);
        assertThat(s.getLastUsedAt()).isEqualTo(NOW);
        assertThat(s.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(30)));
        assertThat(tokens.accessToken()).isEqualTo("access-1");
        assertThat(tokens.expiresInSeconds()).isEqualTo(900);
        assertThat(tokens.refreshMaxAge()).isEqualTo(Duration.ofDays(30));
    }

    @Test
    void refreshRotatesTheTokenAndKeepsThePreviousHash() {
        UserSessionEntity s = session(SID, "old-token", NOW.plus(Duration.ofDays(10)));
        when(repository.findByRefreshTokenHash(RefreshTokens.hash("old-token"))).thenReturn(Optional.of(s));
        when(jwtService.createAccessToken("testuser", SID)).thenReturn("access-2");

        Optional<SessionTokens> result = service.refresh("old-token");

        assertThat(result).isPresent();
        SessionTokens tokens = result.get();
        assertThat(tokens.accessToken()).isEqualTo("access-2");
        assertThat(tokens.refreshToken()).isNotEqualTo("old-token");
        assertThat(s.getRefreshTokenHash()).isEqualTo(RefreshTokens.hash(tokens.refreshToken()));
        assertThat(s.getPreviousRefreshTokenHash()).isEqualTo(RefreshTokens.hash("old-token"));
        assertThat(s.getLastUsedAt()).isEqualTo(NOW);
        // Absolute expiry: rotation does not extend the session.
        assertThat(tokens.refreshMaxAge()).isEqualTo(Duration.ofDays(10));
    }

    @Test
    void reusingARotatedTokenAfterTheGraceWindowRevokesTheSession() {
        UserSessionEntity s = session(SID, "new-token", NOW.plus(Duration.ofDays(10)));
        s.rotate(RefreshTokens.hash("newer-token"), NOW.minusSeconds(21));
        when(repository.findByRefreshTokenHash(RefreshTokens.hash("new-token"))).thenReturn(Optional.empty());
        when(repository.findByPreviousRefreshTokenHash(RefreshTokens.hash("new-token"))).thenReturn(Optional.of(s));

        Optional<SessionTokens> result = service.refresh("new-token");

        assertThat(result).isEmpty();
        assertThat(s.getRevokedAt()).isEqualTo(NOW);
        verify(jwtService, never()).createAccessToken(anyString(), any());
    }

    @Test
    void reusingTheJustRotatedTokenInsideTheGraceWindowRotatesAgain() {
        // Two tabs refreshed with the same cookie: the second (after waiting on the row lock) no longer
        // matches the current hash but matches the previous one within 20 s.
        UserSessionEntity s = session(SID, "old-token", NOW.plus(Duration.ofDays(10)));
        s.rotate(RefreshTokens.hash("first-winner"), NOW.minusSeconds(20));
        when(repository.findByRefreshTokenHash(RefreshTokens.hash("old-token"))).thenReturn(Optional.empty());
        when(repository.findByPreviousRefreshTokenHash(RefreshTokens.hash("old-token"))).thenReturn(Optional.of(s));
        when(jwtService.createAccessToken("testuser", SID)).thenReturn("access-3");

        Optional<SessionTokens> result = service.refresh("old-token");

        assertThat(result).isPresent();
        assertThat(result.get().accessToken()).isEqualTo("access-3");
        assertThat(s.getRevokedAt()).isNull();
        assertThat(s.getRefreshTokenHash()).isEqualTo(RefreshTokens.hash(result.get().refreshToken()));
        assertThat(s.getRefreshRotatedAt()).isEqualTo(NOW);
    }

    @Test
    void graceRetryOnAnEndedSessionIsRejected() {
        UserSessionEntity s = session(SID, "old-token", NOW.plus(Duration.ofDays(10)));
        s.rotate(RefreshTokens.hash("first-winner"), NOW.minusSeconds(5));
        s.revoke(NOW.minusSeconds(1));
        when(repository.findByRefreshTokenHash(RefreshTokens.hash("old-token"))).thenReturn(Optional.empty());
        when(repository.findByPreviousRefreshTokenHash(RefreshTokens.hash("old-token"))).thenReturn(Optional.of(s));

        assertThat(service.refresh("old-token")).isEmpty();
        verify(jwtService, never()).createAccessToken(anyString(), any());
    }

    @Test
    void unknownRefreshTokenIsRejected() {
        when(repository.findByRefreshTokenHash(anyString())).thenReturn(Optional.empty());
        when(repository.findByPreviousRefreshTokenHash(anyString())).thenReturn(Optional.empty());

        assertThat(service.refresh("unknown")).isEmpty();
    }

    @Test
    void missingOrOversizedRefreshTokenIsRejectedWithoutLookup() {
        assertThat(service.refresh(null)).isEmpty();
        assertThat(service.refresh("")).isEmpty();
        assertThat(service.refresh("x".repeat(500))).isEmpty();
        verifyNoInteractions(repository);
    }

    @Test
    void refreshOnRevokedSessionIsRejected() {
        UserSessionEntity s = session(SID, "tok", NOW.plus(Duration.ofDays(10)));
        s.revoke(NOW.minusSeconds(5));
        when(repository.findByRefreshTokenHash(RefreshTokens.hash("tok"))).thenReturn(Optional.of(s));

        assertThat(service.refresh("tok")).isEmpty();
        verify(jwtService, never()).createAccessToken(anyString(), any());
    }

    @Test
    void refreshOnExpiredSessionIsRejected() {
        UserSessionEntity s = session(SID, "tok", NOW.minusSeconds(1));
        when(repository.findByRefreshTokenHash(RefreshTokens.hash("tok"))).thenReturn(Optional.of(s));

        assertThat(service.refresh("tok")).isEmpty();
    }

    @Test
    void logoutRevokesTheCookieSession() {
        UserSessionEntity s = session(SID, "tok", NOW.plus(Duration.ofDays(10)));
        when(repository.findByRefreshTokenHash(RefreshTokens.hash("tok"))).thenReturn(Optional.of(s));

        service.logout("tok");

        assertThat(s.getRevokedAt()).isEqualTo(NOW);
    }

    @Test
    void logoutWithAJustRotatedTokenStillRevokes() {
        UserSessionEntity s = session(SID, "old-token", NOW.plus(Duration.ofDays(10)));
        s.rotate(RefreshTokens.hash("newer"), NOW.minusSeconds(1));
        when(repository.findByRefreshTokenHash(RefreshTokens.hash("old-token"))).thenReturn(Optional.empty());
        when(repository.findByPreviousRefreshTokenHash(RefreshTokens.hash("old-token"))).thenReturn(Optional.of(s));

        service.logout("old-token");

        assertThat(s.getRevokedAt()).isEqualTo(NOW);
    }

    @Test
    void logoutWithoutCookieIsANoOp() {
        service.logout(null);

        verifyNoInteractions(repository);
    }

    @Test
    void findActiveUserRequiresMatchingUsername() {
        UserSessionEntity s = session(SID, "tok", NOW.plus(Duration.ofDays(10)));
        when(repository.findActiveWithUser(SID, NOW)).thenReturn(Optional.of(s));

        assertThat(service.findActiveUser(SID, "someone-else")).isEmpty();
    }

    @Test
    void findActiveUserTouchesLastUsedAtAtMostOncePerMinute() {
        UserSessionEntity fresh = session(SID, "tok", NOW.plus(Duration.ofDays(10)));
        ReflectionTestUtils.setField(fresh, "lastUsedAt", NOW.minusSeconds(30));
        when(repository.findActiveWithUser(SID, NOW)).thenReturn(Optional.of(fresh));

        assertThat(service.findActiveUser(SID, "testuser")).contains(user);
        verify(repository, never()).touch(any(), any());

        ReflectionTestUtils.setField(fresh, "lastUsedAt", NOW.minusSeconds(61));
        service.findActiveUser(SID, "testuser");
        verify(repository).touch(SID, NOW);
    }

    @Test
    void findActiveUserRejectsInactiveSession() {
        when(repository.findActiveWithUser(SID, NOW)).thenReturn(Optional.empty());

        assertThat(service.findActiveUser(SID, "testuser")).isEmpty();
    }

    @Test
    void listMarksTheCurrentSession() {
        when(repository.findActiveByUserId(7L, NOW)).thenReturn(List.of(
                session(SID, "a", NOW.plus(Duration.ofDays(1))),
                session(OTHER_SID, "b", NOW.plus(Duration.ofDays(1)))));

        List<SessionResponse> list = service.listActive(7L, SID);

        assertThat(list).extracting(SessionResponse::id).containsExactly(SID, OTHER_SID);
        assertThat(list).extracting(SessionResponse::current).containsExactly(true, false);
        assertThat(list.get(0).device()).isEqualTo("Chrome on Windows");
    }

    @Test
    void revokingAnotherUsersSessionIsNotFound() {
        when(repository.revokeOwned(OTHER_SID, 7L, NOW)).thenReturn(0);

        assertThatThrownBy(() -> service.revoke(7L, OTHER_SID))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Session not found.");
    }

    @Test
    void revokingOwnSessionSucceeds() {
        when(repository.revokeOwned(OTHER_SID, 7L, NOW)).thenReturn(1);

        service.revoke(7L, OTHER_SID);

        verify(repository).revokeOwned(OTHER_SID, 7L, NOW);
    }

    @Test
    void logoutOthersKeepsTheCurrentSession() {
        service.revokeOthers(7L, SID);

        verify(repository).revokeAllExcept(7L, SID, NOW);
    }

    @Test
    void cleanupDeletesSessionsEndedMoreThanSevenDaysAgo() {
        service.deleteStaleSessions();

        verify(repository).deleteEndedBefore(NOW.minus(Duration.ofDays(7)));
    }
}
