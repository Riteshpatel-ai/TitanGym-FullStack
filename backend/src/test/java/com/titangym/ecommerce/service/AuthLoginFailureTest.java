package com.titangym.ecommerce.service;

import com.titangym.ecommerce.dto.UserDTO.LoginRequestDTO;
import com.titangym.ecommerce.exception.UnauthorizedException;
import com.titangym.ecommerce.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Unknown users and wrong passwords must look the same: same exception, same bcrypt work, same message. */
class AuthLoginFailureTest {

    @Test
    void unknownUserThrowsUsernameNotFound() {
        UserRepository repo = mock(UserRepository.class);
        when(repo.findByUsernameOrEmail("nobody", "nobody")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new AuthUserDetailService(repo).loadUserByUsername("nobody"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void unknownUserStillRunsThePasswordCheckAndLooksLikeABadPassword() {
        UserRepository repo = mock(UserRepository.class);
        when(repo.findByUsernameOrEmail(anyString(), anyString())).thenReturn(Optional.empty());
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode(anyString())).thenReturn("dummy-hash");
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(new AuthUserDetailService(repo));
        provider.setPasswordEncoder(encoder);

        assertThatThrownBy(() -> provider.authenticate(
                new UsernamePasswordAuthenticationToken("nobody", "test-password")))
                .isInstanceOf(BadCredentialsException.class);
        // Timing protection: the presented password is checked against a dummy hash.
        verify(encoder).matches(eq("test-password"), any());
    }

    @Test
    void loginFailuresMapToOneGeneric401Message() {
        AuthenticationManager manager = mock(AuthenticationManager.class);
        UserSessionService sessions = mock(UserSessionService.class);
        AuthService service = new AuthService(mock(UserRepository.class), mock(PasswordEncoder.class), manager, sessions);

        when(manager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));
        assertThatThrownBy(() -> service.login(new LoginRequestDTO("nobody", "test-password"), null))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Invalid username or password");

        doThrow(new InternalAuthenticationServiceException("db down")).when(manager).authenticate(any());
        assertThatThrownBy(() -> service.login(new LoginRequestDTO("nobody", "test-password"), null))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Invalid username or password");
        verifyNoInteractions(sessions);
    }
}
