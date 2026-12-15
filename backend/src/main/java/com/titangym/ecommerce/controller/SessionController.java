package com.titangym.ecommerce.controller;

import com.titangym.ecommerce.dto.AuthDTO.SessionResponse;
import com.titangym.ecommerce.model.UserPrincipal;
import com.titangym.ecommerce.service.UserSessionService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * The caller's signed-in devices. Authenticated (SecurityConfig: anyRequest().authenticated()); every call is
 * scoped to the caller's own user id.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class SessionController {

    private final UserSessionService sessionService;

    public SessionController(UserSessionService sessionService) {
        this.sessionService = sessionService;
    }

    @GetMapping("/sessions")
    public List<SessionResponse> list(@AuthenticationPrincipal UserPrincipal principal) {
        return sessionService.listActive(principal.getUser().getId(), principal.getSessionId());
    }

    @DeleteMapping("/sessions/{id}")
    public ResponseEntity<Void> revoke(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        sessionService.revoke(principal.getUser().getId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout-others")
    public ResponseEntity<Void> logoutOthers(@AuthenticationPrincipal UserPrincipal principal) {
        sessionService.revokeOthers(principal.getUser().getId(), principal.getSessionId());
        return ResponseEntity.noContent().build();
    }
}
