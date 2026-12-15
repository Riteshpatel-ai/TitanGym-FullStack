package com.titangym.ecommerce.service;

import java.time.Duration;

/**
 * Tokens handed to the client at login or refresh.
 *
 * @param accessToken      the JWT for the Authorization header
 * @param expiresInSeconds access token lifetime
 * @param refreshToken     the raw refresh token, sent only in the HttpOnly cookie
 * @param refreshMaxAge    cookie lifetime: the time left until the session expires
 */
public record SessionTokens(String accessToken, long expiresInSeconds, String refreshToken, Duration refreshMaxAge) {
}
