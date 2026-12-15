package com.titangym.ecommerce.controller;

import com.titangym.ecommerce.config.JsonAuthenticationEntryPoint;
import com.titangym.ecommerce.config.RefreshTokenCookies;
import com.titangym.ecommerce.dto.AuthDTO.AccessTokenResponse;
import com.titangym.ecommerce.dto.UserDTO.LoginRequestDTO;
import com.titangym.ecommerce.dto.UserDTO.UserRequestDTO;
import com.titangym.ecommerce.dto.UserDTO.UserResponseDTO;
import com.titangym.ecommerce.exception.ForbiddenException;
import com.titangym.ecommerce.service.AuthService;
import com.titangym.ecommerce.service.SessionTokens;
import com.titangym.ecommerce.service.UserSessionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Register, login, refresh and logout. The refresh token lives only in the HttpOnly {@code tg_refresh} cookie;
 * the cookie endpoints require {@code X-Requested-With: titangym}, which a cross-site form cannot send.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    static final String APP_HEADER = "X-Requested-With";
    private static final String APP_HEADER_VALUE = "titangym";

    private final AuthService authService;
    private final UserSessionService sessionService;
    private final RefreshTokenCookies cookies;

    public AuthController(AuthService authService, UserSessionService sessionService, RefreshTokenCookies cookies) {
        this.authService = authService;
        this.sessionService = sessionService;
        this.cookies = cookies;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponseDTO> register(@Valid @RequestBody UserRequestDTO userRequestDTO) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authService.register(userRequestDTO));
    }

    @PostMapping("/login")
    public ResponseEntity<AccessTokenResponse> login(
            @Valid @RequestBody LoginRequestDTO loginRequestDTO,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent) {
        return withTokens(authService.login(loginRequestDTO, userAgent));
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(
            @RequestHeader(value = APP_HEADER, required = false) String appHeader,
            @CookieValue(value = RefreshTokenCookies.NAME, required = false) String refreshToken) {
        requireAppHeader(appHeader);
        return sessionService.refresh(refreshToken)
                .<ResponseEntity<?>>map(this::withTokens)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .header(HttpHeaders.SET_COOKIE, cookies.clear().toString())
                        .body(Map.of("error", JsonAuthenticationEntryPoint.SESSION_ENDED)));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestHeader(value = APP_HEADER, required = false) String appHeader,
            @CookieValue(value = RefreshTokenCookies.NAME, required = false) String refreshToken) {
        requireAppHeader(appHeader);
        sessionService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.clear().toString())
                .build();
    }

    private ResponseEntity<AccessTokenResponse> withTokens(SessionTokens tokens) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookies.issue(tokens.refreshToken(), tokens.refreshMaxAge()).toString())
                .body(new AccessTokenResponse(tokens.accessToken(), tokens.expiresInSeconds()));
    }

    private static void requireAppHeader(String value) {
        if (!APP_HEADER_VALUE.equals(value)) {
            throw new ForbiddenException("Missing request header.");
        }
    }
}
