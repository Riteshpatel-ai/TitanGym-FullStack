package com.titangym.ecommerce.dto.AuthDTO;

/** Body of login and refresh responses; the refresh token travels only in the cookie. */
public record AccessTokenResponse(String token, long expiresIn) {
}
