package com.titangym.ecommerce.config;

import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.UserPrincipal;
import com.titangym.ecommerce.service.JWTService;
import com.titangym.ecommerce.service.UserSessionService;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class JwtFilterTest {

    private static final UUID SID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private JWTService jwtService;
    private UserSessionService sessionService;
    private JwtFilter filter;
    private FilterChain chain;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        jwtService = mock(JWTService.class);
        sessionService = mock(UserSessionService.class);
        filter = new JwtFilter(jwtService, sessionService);
        chain = mock(FilterChain.class);
        request = new MockHttpServletRequest("GET", "/api/v1/cart");
        response = new MockHttpServletResponse();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void activeSessionAuthenticatesWithSessionIdOnPrincipal() throws Exception {
        request.addHeader("Authorization", "Bearer good");
        when(jwtService.parse("good")).thenReturn(new JWTService.AccessTokenClaims("testuser", SID));
        when(sessionService.findActiveUser(SID, "testuser"))
                .thenReturn(Optional.of(new UserEntity(7L, "testuser", "hashed", "t@example.com")));

        filter.doFilter(request, response, chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();
        assertThat(principal.getUser().getId()).isEqualTo(7L);
        assertThat(principal.getSessionId()).isEqualTo(SID);
        verify(chain).doFilter(request, response);
    }

    @Test
    void revokedOrExpiredSessionLeavesRequestUnauthenticated() throws Exception {
        request.addHeader("Authorization", "Bearer good");
        when(jwtService.parse("good")).thenReturn(new JWTService.AccessTokenClaims("testuser", SID));
        when(sessionService.findActiveUser(SID, "testuser")).thenReturn(Optional.empty());

        filter.doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain).doFilter(request, response);
    }

    @Test
    void malformedTokenDoesNotThrowAndSkipsSessionLookup() throws Exception {
        request.addHeader("Authorization", "Bearer junk");
        when(jwtService.parse("junk")).thenThrow(new MalformedJwtException("bad"));

        filter.doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(sessionService);
        verify(chain).doFilter(request, response);
    }

    @Test
    void expiredTokenDoesNotThrow() throws Exception {
        request.addHeader("Authorization", "Bearer old");
        when(jwtService.parse("old")).thenThrow(new ExpiredJwtException(null, null, "expired"));

        filter.doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain).doFilter(request, response);
    }

    @Test
    void emptyBearerValueDoesNotThrow() throws Exception {
        request.addHeader("Authorization", "Bearer ");
        when(jwtService.parse(any())).thenThrow(new IllegalArgumentException("empty"));

        filter.doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain).doFilter(request, response);
    }

    @Test
    void requestWithoutTokenPassesThrough() throws Exception {
        filter.doFilter(request, response, chain);

        verifyNoInteractions(jwtService, sessionService);
        verify(chain).doFilter(request, response);
    }
}
