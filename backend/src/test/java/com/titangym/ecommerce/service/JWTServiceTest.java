package com.titangym.ecommerce.service;

import com.titangym.ecommerce.config.AuthProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JWTServiceTest {

    private static final String SECRET = "test-only-secret-0123456789abcdef-0123456789";
    private static final AuthProperties PROPS = new AuthProperties(Duration.ofMinutes(15), Duration.ofDays(30), true, "Lax", Duration.ofSeconds(20));

    private final JWTService service = new JWTService(SECRET, PROPS, Clock.systemUTC());

    @Test
    void accessTokenCarriesSubjectSessionIdIssuerAndJti() {
        UUID sid = UUID.randomUUID();

        String token = service.createAccessToken("testuser", sid);

        Claims claims = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .build().parseSignedClaims(token).getPayload();
        assertThat(claims.getSubject()).isEqualTo("testuser");
        assertThat(claims.get("sid", String.class)).isEqualTo(sid.toString());
        assertThat(claims.getIssuer()).isEqualTo("titangym");
        assertThat(claims.getId()).isNotBlank();
        assertThat(Duration.between(claims.getIssuedAt().toInstant(), claims.getExpiration().toInstant()))
                .isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void parseReturnsUsernameAndSessionId() {
        UUID sid = UUID.randomUUID();

        JWTService.AccessTokenClaims claims = service.parse(service.createAccessToken("testuser", sid));

        assertThat(claims.username()).isEqualTo("testuser");
        assertThat(claims.sessionId()).isEqualTo(sid);
    }

    @Test
    void expiredTokenIsRejected() {
        Clock past = Clock.fixed(Instant.now().minus(Duration.ofHours(1)), ZoneOffset.UTC);
        String expired = new JWTService(SECRET, PROPS, past).createAccessToken("testuser", UUID.randomUUID());

        assertThatThrownBy(() -> service.parse(expired)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        String foreign = new JWTService("another-test-secret-0123456789abcdef-xyz", PROPS, Clock.systemUTC())
                .createAccessToken("testuser", UUID.randomUUID());

        assertThatThrownBy(() -> service.parse(foreign)).isInstanceOf(JwtException.class);
    }

    @Test
    void malformedTokenIsRejected() {
        assertThatThrownBy(() -> service.parse("not.a.jwt")).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenWithoutSessionIdIsRejected() {
        String noSid = Jwts.builder().subject("testuser").issuer("titangym")
                .expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThatThrownBy(() -> service.parse(noSid)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenFromAnotherIssuerIsRejected() {
        String other = Jwts.builder().subject("testuser").issuer("someone-else")
                .claim("sid", UUID.randomUUID().toString())
                .expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThatThrownBy(() -> service.parse(other)).isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretFailsFastWithoutRevealingIt() {
        assertThatThrownBy(() -> new JWTService("short-test-secret", PROPS, Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32 bytes")
                .hasMessageNotContaining("short-test-secret");
    }

    @Test
    void missingSecretFailsFast() {
        assertThatThrownBy(() -> new JWTService(null, PROPS, Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class);
    }
}
