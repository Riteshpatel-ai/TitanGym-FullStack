package com.titangym.ecommerce.config;

import com.titangym.ecommerce.controller.AuthController;
import com.titangym.ecommerce.controller.SessionController;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.service.AuthService;
import com.titangym.ecommerce.service.JWTService;
import com.titangym.ecommerce.service.UserSessionService;
import io.jsonwebtoken.MalformedJwtException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs the real security filter chain (SecurityConfig + JwtFilter) with mocked services; no database.
 */
@WebMvcTest(controllers = {AuthController.class, SessionController.class}, properties = {
        "app.frontend-url=http://shop.test/",
        "app.cors.extra-origins=http://extra.test, ",
        "app.auth.access-ttl=PT15M",
        "app.auth.refresh-ttl=P30D",
        "app.auth.cookie-secure=true",
        "app.auth.cookie-same-site=Lax"
})
@Import({SecurityConfig.class, AuthConfig.class, RefreshTokenCookies.class})
class SecurityConfigTest {

    private static final UUID SID = UUID.fromString("00000000-0000-0000-0000-00000000000a");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FilterRegistrationBean<JwtFilter> jwtFilterRegistration;

    @MockitoBean
    private JWTService jwtService;

    @MockitoBean
    private UserSessionService sessionService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void protectedEndpointWithoutTokenIs401Json() throws Exception {
        mockMvc.perform(get("/api/v1/auth/sessions"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Your session has ended. Sign in again."));
    }

    @Test
    void malformedTokenIs401NotServerError() throws Exception {
        when(jwtService.parse("junk")).thenThrow(new MalformedJwtException("bad"));

        mockMvc.perform(get("/api/v1/auth/sessions").header("Authorization", "Bearer junk"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Your session has ended. Sign in again."));
    }

    @Test
    void revokedSessionTokenIs401() throws Exception {
        when(jwtService.parse("good")).thenReturn(new JWTService.AccessTokenClaims("testuser", SID));
        when(sessionService.findActiveUser(SID, "testuser")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/auth/sessions").header("Authorization", "Bearer good"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void activeSessionTokenIsAccepted() throws Exception {
        when(jwtService.parse("good")).thenReturn(new JWTService.AccessTokenClaims("testuser", SID));
        when(sessionService.findActiveUser(SID, "testuser"))
                .thenReturn(Optional.of(new UserEntity(7L, "testuser", "hashed", "t@example.com")));
        when(sessionService.listActive(7L, SID)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/auth/sessions").header("Authorization", "Bearer good"))
                .andExpect(status().isOk());
    }

    @Test
    void refreshIsPublicAndReachesTheController() throws Exception {
        when(sessionService.refresh(null)).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/v1/auth/refresh").header("X-Requested-With", "titangym"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
        verify(sessionService).refresh(null);
    }

    @Test
    void logoutIsPublic() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout").header("X-Requested-With", "titangym"))
                .andExpect(status().isNoContent());
    }

    @Test
    void corsPreflightFromFrontendAllowsCredentialsAndAppHeader() throws Exception {
        mockMvc.perform(options("/api/v1/auth/refresh")
                        .header("Origin", "http://shop.test")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "x-requested-with, content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://shop.test"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    void corsPreflightFromExtraOriginIsAllowed() throws Exception {
        mockMvc.perform(options("/api/v1/cart")
                        .header("Origin", "http://extra.test")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://extra.test"));
    }

    @Test
    void jwtFilterIsNotRegisteredAsAPlainServletFilter() {
        assertThat(jwtFilterRegistration.isEnabled()).isFalse();
    }

    @Test
    void corsPreflightFromUnknownOriginIsRejected() throws Exception {
        mockMvc.perform(options("/api/v1/auth/refresh")
                        .header("Origin", "http://evil.test")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }
}
