package com.placemate.security;

import com.placemate.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tells Spring Security how to find a user: by email, in our MySQL "users" table.
 * It is used in two places:
 *  - login (Spring's DaoAuthenticationProvider calls it, then checks the BCrypt password), and
 *  - every authenticated request (JwtAuthFilter calls it to get the CURRENT role and enabled flag).
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** readOnly = true: no writes happen, so the database can skip some bookkeeping. */
    @Override
    @Transactional(readOnly = true)
    public AuthenticatedUser loadUserByUsername(String email) throws UsernameNotFoundException {
        return userRepository.findByEmailIgnoreCase(email == null ? "" : email.trim())
                .map(AuthenticatedUser::from)
                .orElseThrow(() -> new UsernameNotFoundException("No user with the given email"));
    }
}
