package com.titangym.ecommerce.service;

import com.titangym.ecommerce.config.AuthProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Issues and verifies short-lived HS256 access tokens. Each token names the login session ({@code sid}) it
 * belongs to, so ending the session ends the token at once (checked by JwtFilter).
 */
@Service
public class JWTService {

    static final String ISSUER = "titangym";
    static final String SESSION_ID_CLAIM = "sid";
    private static final int MIN_SECRET_BYTES = 32;

    /** The verified claims the application uses. */
    public record AccessTokenClaims(String username, UUID sessionId) {
    }

    private final SecretKey key;
    private final Duration accessTtl;
    private final Clock clock;

    public JWTService(@Value("${jwt.secret}") String secret, AuthProperties authProperties, Clock clock) {
        byte[] secretBytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < MIN_SECRET_BYTES) {
            // Never include the secret itself in the message.
            throw new IllegalStateException("jwt.secret must be at least 32 bytes (256 bits) for HS256; "
                    + "set JWT_SECRET to a long random value");
        }
        this.key = Keys.hmacShaKeyFor(secretBytes);
        this.accessTtl = authProperties.accessTtl();
        this.clock = clock;
    }

    public String createAccessToken(String username, UUID sessionId) {
        Instant now = clock.instant();
        return Jwts.builder()
                .subject(username)
                .issuer(ISSUER)
                .id(UUID.randomUUID().toString())
                .claim(SESSION_ID_CLAIM, sessionId.toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTtl)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * Verifies signature, expiry and issuer.
     *
     * @throws JwtException             if the token is invalid, expired or lacks a session id
     * @throws IllegalArgumentException if the token is empty
     */
    public AccessTokenClaims parse(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(ISSUER)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        String subject = claims.getSubject();
        String sid = claims.get(SESSION_ID_CLAIM, String.class);
        if (subject == null || subject.isBlank() || sid == null) {
            throw new MalformedJwtException("Access token lacks subject or session id");
        }
        try {
            return new AccessTokenClaims(subject, UUID.fromString(sid));
        } catch (IllegalArgumentException e) {
            throw new MalformedJwtException("Access token has an invalid session id", e);
        }
    }
}
