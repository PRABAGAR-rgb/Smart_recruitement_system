package com.ats.recruitment.config;

import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.service.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Idempotently seeds the initial SUPER_ADMIN user from environment variables / local configuration
 * when no SUPER_ADMIN account exists yet. Never logs or exposes plaintext passwords.
 */
@Component
public class AdminBootstrapRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final BootstrapAdminProperties properties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrapRunner(
            BootstrapAdminProperties properties,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        String configuredUsername = trimToNull(properties.getUsername());
        String password = properties.getPassword();
        boolean envCredentialsConfigured = configuredUsername != null && password != null && !password.isBlank();

        if (!properties.isEnabled() && !envCredentialsConfigured) {
            return;
        }

        String configuredRole = trimToNull(properties.getRole());
        if (configuredRole != null && !Role.SUPER_ADMIN.name().equalsIgnoreCase(configuredRole)) {
            log.warn("Super Admin bootstrap skipped because configured role '{}' is not SUPER_ADMIN.", configuredRole);
            return;
        }

        // Guarantee single initial Super Admin bootstrap and zero duplicates across restarts.
        if (userRepository.existsByRole(Role.SUPER_ADMIN)) {
            return;
        }

        if (password == null || password.length() < 8) {
            log.warn("Super Admin bootstrap skipped because initial password is missing or shorter than 8 characters.");
            return;
        }

        String email = AuthService.normalizeEmail(properties.getEmail());
        if (email.isBlank()) {
            if (configuredUsername == null) {
                log.warn("Super Admin bootstrap skipped because neither username nor email was configured.");
                return;
            }
            email = deriveInternalEmail(configuredUsername);
        }

        if (configuredUsername != null && userRepository.existsByUsernameIgnoreCase(configuredUsername)) {
            log.warn("Super Admin bootstrap skipped because username '{}' already exists.", configuredUsername);
            return;
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            log.warn("Super Admin bootstrap skipped because an account already exists for '{}'.", email);
            return;
        }

        String fullName = trimToNull(properties.getFullName());
        if (fullName == null) {
            fullName = configuredUsername != null ? configuredUsername : "Super Administrator";
        }

        User superAdmin = new User();
        superAdmin.setFullName(fullName);
        superAdmin.setUsername(configuredUsername);
        superAdmin.setEmail(email);
        superAdmin.setPasswordHash(passwordEncoder.encode(password));
        superAdmin.setRole(Role.SUPER_ADMIN);
        superAdmin.setActive(true);
        userRepository.save(superAdmin);

        log.info(
                "Bootstrapped initial SUPER_ADMIN account (username='{}', status=ACTIVE).",
                configuredUsername != null ? configuredUsername : email
        );
    }

    private static String deriveInternalEmail(String username) {
        String localPart = username.trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", ".")
                .replaceAll("^\\.|\\.$", "");
        if (localPart.isBlank()) {
            localPart = "superadmin";
        }
        return localPart + "@superadmin.smartats.local";
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
