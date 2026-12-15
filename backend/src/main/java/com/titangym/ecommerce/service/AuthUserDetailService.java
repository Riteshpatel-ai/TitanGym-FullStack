package com.titangym.ecommerce.service;

import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.UserPrincipal;
import com.titangym.ecommerce.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class AuthUserDetailService implements UserDetailsService {

    private final UserRepository userRepository;

    @Autowired
    public AuthUserDetailService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        UserEntity user = (UserEntity) userRepository.findByUsernameOrEmail(identifier,identifier)
                // UsernameNotFoundException lets DaoAuthenticationProvider run its dummy password check, so an
                // unknown user takes as long as a wrong password and gets the same "Bad credentials" result.
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        return new UserPrincipal(user);
    }
}
