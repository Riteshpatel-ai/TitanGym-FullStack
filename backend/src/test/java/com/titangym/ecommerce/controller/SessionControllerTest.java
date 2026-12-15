package com.titangym.ecommerce.controller;

import com.titangym.ecommerce.dto.AuthDTO.SessionResponse;
import com.titangym.ecommerce.exception.GlobalExceptionHandler;
import com.titangym.ecommerce.exception.NotFoundException;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.UserPrincipal;
import com.titangym.ecommerce.service.UserSessionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SessionControllerTest {

    private static final UUID SID = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID OTHER_SID = UUID.fromString("00000000-0000-0000-0000-00000000000b");

    private UserSessionService sessionService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        sessionService = mock(UserSessionService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new SessionController(sessionService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
        UserPrincipal principal = new UserPrincipal(new UserEntity(7L, "testuser", "hashed", "t@example.com"), SID);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listReturnsCallersSessionsWithCurrentFlag() throws Exception {
        Instant t = Instant.parse("2026-12-15T10:00:00Z");
        when(sessionService.listActive(7L, SID)).thenReturn(List.of(
                new SessionResponse(SID, "Chrome on Windows", t, t, true),
                new SessionResponse(OTHER_SID, "Safari on iOS", t, t, false)));

        mockMvc.perform(get("/api/v1/auth/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(SID.toString()))
                .andExpect(jsonPath("$[0].device").value("Chrome on Windows"))
                .andExpect(jsonPath("$[0].current").value(true))
                .andExpect(jsonPath("$[1].current").value(false))
                .andExpect(jsonPath("$[0].createdAt").exists())
                .andExpect(jsonPath("$[0].lastUsedAt").exists());
    }

    @Test
    void deletingOwnSessionReturns204() throws Exception {
        mockMvc.perform(delete("/api/v1/auth/sessions/" + OTHER_SID))
                .andExpect(status().isNoContent());
        verify(sessionService).revoke(7L, OTHER_SID);
    }

    @Test
    void deletingAnotherUsersSessionReturns404() throws Exception {
        doThrow(new NotFoundException("Session not found.")).when(sessionService).revoke(7L, OTHER_SID);

        mockMvc.perform(delete("/api/v1/auth/sessions/" + OTHER_SID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Session not found."));
    }

    @Test
    void deletingWithAMalformedIdIs400WithJsonError() throws Exception {
        mockMvc.perform(delete("/api/v1/auth/sessions/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid request."));
    }

    @Test
    void logoutOthersKeepsCurrentSession() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout-others"))
                .andExpect(status().isNoContent());
        verify(sessionService).revokeOthers(7L, SID);
    }
}
