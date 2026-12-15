package com.titangym.ecommerce.controller;

import com.titangym.ecommerce.config.AuthProperties;
import com.titangym.ecommerce.config.RefreshTokenCookies;
import com.titangym.ecommerce.dto.UserDTO.LoginRequestDTO;
import com.titangym.ecommerce.exception.GlobalExceptionHandler;
import com.titangym.ecommerce.exception.UnauthorizedException;
import com.titangym.ecommerce.service.AuthService;
import com.titangym.ecommerce.service.SessionTokens;
import com.titangym.ecommerce.service.UserSessionService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Duration;
import java.util.Optional;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTest {

    private static final String LOGIN_BODY = "{\"identifier\":\"testuser\",\"password\":\"test-password\"}";
    private static final SessionTokens TOKENS =
            new SessionTokens("access-1", 900, "refresh-1", Duration.ofDays(30));

    private AuthService authService;
    private UserSessionService sessionService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        authService = mock(AuthService.class);
        sessionService = mock(UserSessionService.class);
        RefreshTokenCookies cookies = new RefreshTokenCookies(
                new AuthProperties(Duration.ofMinutes(15), Duration.ofDays(30), true, "None", Duration.ofSeconds(20)));
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService, sessionService, cookies))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void loginReturnsAccessTokenAndSetsHttpOnlyRefreshCookie() throws Exception {
        when(authService.login(any(LoginRequestDTO.class), eq("TestAgent/1.0"))).thenReturn(TOKENS);

        mockMvc.perform(post("/api/v1/auth/login").header("User-Agent", "TestAgent/1.0")
                        .contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("access-1"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString("tg_refresh=refresh-1"),
                        containsString("Path=/api/v1/auth"),
                        containsString("Max-Age=2592000"),
                        containsString("HttpOnly"),
                        containsString("Secure"),
                        containsString("SameSite=None"))));
    }

    @Test
    void loginFailureIs401WithGenericMessage() throws Exception {
        when(authService.login(any(LoginRequestDTO.class), any()))
                .thenThrow(new UnauthorizedException("Invalid username or password"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid username or password"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void malformedJsonIs400WithJsonError() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid request."));
        verifyNoInteractions(authService);
    }

    @Test
    void refreshWithoutAppHeaderIs403() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("tg_refresh", "refresh-1")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Missing request header."));
        verifyNoInteractions(sessionService);
    }

    @Test
    void refreshWithWrongAppHeaderIs403() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh").header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("tg_refresh", "refresh-1")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(sessionService);
    }

    @Test
    void refreshRotatesCookieAndReturnsNewAccessToken() throws Exception {
        when(sessionService.refresh("refresh-1")).thenReturn(Optional.of(
                new SessionTokens("access-2", 900, "refresh-2", Duration.ofDays(29))));

        mockMvc.perform(post("/api/v1/auth/refresh").header("X-Requested-With", "titangym")
                        .cookie(new Cookie("tg_refresh", "refresh-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("access-2"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString("tg_refresh=refresh-2"),
                        containsString("Max-Age=2505600"))));
    }

    @Test
    void refreshWithoutCookieIs401AndClearsCookie() throws Exception {
        when(sessionService.refresh(null)).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/v1/auth/refresh").header("X-Requested-With", "titangym"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Your session has ended. Sign in again."))
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString("tg_refresh=;"), containsString("Max-Age=0"),
                        containsString("Path=/api/v1/auth"))));
    }

    @Test
    void refreshWithReusedTokenIs401AndClearsCookie() throws Exception {
        when(sessionService.refresh("stolen")).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/v1/auth/refresh").header("X-Requested-With", "titangym")
                        .cookie(new Cookie("tg_refresh", "stolen")))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
    }

    @Test
    void logoutRevokesSessionClearsCookieAndReturns204() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout").header("X-Requested-With", "titangym")
                        .cookie(new Cookie("tg_refresh", "refresh-1")))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
        verify(sessionService).logout("refresh-1");
    }

    @Test
    void logoutWithoutCookieStillReturns204() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout").header("X-Requested-With", "titangym"))
                .andExpect(status().isNoContent());
        verify(sessionService).logout(null);
    }

    @Test
    void logoutWithoutAppHeaderIs403() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout").cookie(new Cookie("tg_refresh", "refresh-1")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Missing request header."));
        verifyNoInteractions(sessionService);
    }
}
