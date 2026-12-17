package com.ats.recruitment.security;

import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Loads user credentials and authorities from MySQL for authentication and JWT validation.
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        if (identifier == null || identifier.isBlank()) {
            throw new UsernameNotFoundException("Username or email is required");
        }
        String trimmed = identifier.trim();
        User user = userRepository.findByEmailIgnoreCase(trimmed)
                .or(() -> userRepository.findByUsernameIgnoreCase(trimmed))
                .orElseThrow(() -> new UsernameNotFoundException("User not found for identifier: " + trimmed));
        return new AuthenticatedUser(user);
    }
}
