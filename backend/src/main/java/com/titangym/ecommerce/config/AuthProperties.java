package com.titangym.ecommerce.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.Locale;

/**
 * Login session settings ({@code app.auth.*}). Invalid values stop the application at startup.
 *
 * @param accessTtl      lifetime of an access token (JWT)
 * @param refreshTtl     absolute lifetime of a session and its refresh cookie
 * @param cookieSecure   send the refresh cookie only over HTTPS
 * @param cookieSameSite SameSite attribute of the refresh cookie: Strict, Lax or None (None needs Secure)
 * @param reuseGrace     how long after a rotation the previous refresh token is still accepted as a benign
 *                       retry (two tabs refreshing at once) instead of being treated as theft
 */
@ConfigurationProperties(prefix = "app.auth")
public record AuthProperties(Duration accessTtl, Duration refreshTtl, boolean cookieSecure, String cookieSameSite,
                             Duration reuseGrace) {

    public AuthProperties {
        if (accessTtl == null || accessTtl.isZero() || accessTtl.isNegative()) {
            throw new IllegalStateException("app.auth.access-ttl must be a positive duration, e.g. PT15M");
        }
        if (refreshTtl == null || refreshTtl.isZero() || refreshTtl.isNegative()) {
            throw new IllegalStateException("app.auth.refresh-ttl must be a positive duration, e.g. P30D");
        }
        if (reuseGrace == null || reuseGrace.isNegative()) {
            throw new IllegalStateException("app.auth.reuse-grace must be zero or a positive duration, e.g. PT20S");
        }
        cookieSameSite = normaliseSameSite(cookieSameSite);
        if ("None".equals(cookieSameSite) && !cookieSecure) {
            throw new IllegalStateException("app.auth.cookie-same-site=None requires app.auth.cookie-secure=true");
        }
    }

    private static String normaliseSameSite(String value) {
        String v = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        return switch (v) {
            case "strict" -> "Strict";
            case "lax" -> "Lax";
            case "none" -> "None";
            default -> throw new IllegalStateException("app.auth.cookie-same-site must be Strict, Lax or None");
        };
    }
}
