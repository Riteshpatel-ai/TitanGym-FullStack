package com.titangym.ecommerce.service;

import com.titangym.ecommerce.dto.UserDTO.LoginRequestDTO;
import com.titangym.ecommerce.dto.UserDTO.UserRequestDTO;
import com.titangym.ecommerce.dto.UserDTO.UserResponseDTO;
import com.titangym.ecommerce.exception.BadRequestException;
import com.titangym.ecommerce.exception.UnauthorizedException;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.UserPrincipal;
import com.titangym.ecommerce.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    /**
     * Repository for user data.
     */
    private final UserRepository userRepository;
    /**
     * Password encoder for hashing passwords.
     */
    private final PasswordEncoder passwordEncoder;
    /**
     * Authentication manager for handling authentication.
     */
    private final AuthenticationManager authenticationManager;
    /**
     * Login sessions: issues the access and refresh tokens.
     */
    private final UserSessionService sessionService;

    /**
     * Constructor for AuthService.
     *
     * @param userRepository         the repository for user data
     * @param passwordEncoder        the password encoder for hashing passwords
     * @param authenticationManager  the authentication manager for handling authentication
     * @param sessionService         the login session service that issues tokens
     */
    @Autowired
    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager, UserSessionService sessionService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.sessionService = sessionService;
    }

    /**
     * Registers a new user.
     *
     * @param userRequestDTO contains the user details
     * @return UserResponseDTO containing the registered user's details
     * @throws BadRequestException if the username or email already exists
     */
    public UserResponseDTO register(UserRequestDTO userRequestDTO) {
        if (userRepository.existsByUsername(userRequestDTO.getUsername())) {
            throw new BadRequestException("Username already exists");
        }

        if (userRepository.existsByEmail(userRequestDTO.getEmail())) {
            throw new BadRequestException("Email already exists");
        }

        UserEntity user = new UserEntity(
                userRequestDTO.getUsername(),
                passwordEncoder.encode(userRequestDTO.getPassword()),
                userRequestDTO.getEmail()
        );

        userRepository.save(user);
        return new UserResponseDTO(user.getId(), user.getUsername(), user.getEmail());
    }

    /**
     * Authenticates the user and starts a new login session for this device.
     *
     * @param loginRequestDTO contains the username and password
     * @param userAgent       the client's User-Agent, used only to label the device
     * @return the access token and the refresh token for the cookie
     * @throws UnauthorizedException if authentication fails (one generic message for every cause)
     */
    public SessionTokens login(LoginRequestDTO loginRequestDTO, String userAgent) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            loginRequestDTO.getIdentifier(),
                            loginRequestDTO.getPassword()
                    )
            );
        } catch (AuthenticationException e) {
            throw new UnauthorizedException("Invalid username or password");
        }

        UserEntity user = ((UserPrincipal) authentication.getPrincipal()).getUser();
        return sessionService.startSession(user, userAgent);
    }



}
