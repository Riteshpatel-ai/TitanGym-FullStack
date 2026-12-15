package com.titangym.ecommerce.config;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Builds the HttpOnly refresh-token cookie. Its path limits it to the auth endpoints, so ordinary API calls never
 * carry it.
 */
@Component
public class RefreshTokenCookies {

    public static final String NAME = "tg_refresh";
    private static final String PATH = "/api/v1/auth";

    private final AuthProperties properties;

    public RefreshTokenCookies(AuthProperties properties) {
        this.properties = properties;
    }

    public ResponseCookie issue(String refreshToken, Duration maxAge) {
        return base(refreshToken).maxAge(maxAge).build();
    }

    public ResponseCookie clear() {
        return base("").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(properties.cookieSecure())
                .sameSite(properties.cookieSameSite())
                .path(PATH);
    }
}
