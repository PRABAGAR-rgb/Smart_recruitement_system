package com.ats.recruitment.security;

import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final String VALID_SECRET = "unit-test-jwt-secret-key-at-least-32-characters";

    @Test
    void generateAndParseClaimsReturnsExpectedUserMetadata() {
        JwtService jwtService = buildJwtService(VALID_SECRET, 60_000L);
        User user = createUser(42L, "candidate@example.com", Role.CANDIDATE);

        String token = jwtService.generateToken(user);
        Claims claims = jwtService.parseClaims(token);

        assertEquals("candidate@example.com", claims.getSubject());
        assertEquals(42, ((Number) claims.get("userId")).intValue());
        assertEquals("CANDIDATE", claims.get("role", String.class));
    }

    @Test
    void parseClaimsRejectsExpiredToken() throws InterruptedException {
        JwtService jwtService = buildJwtService(VALID_SECRET, 1L);
        User user = createUser(7L, "expired@example.com", Role.RECRUITER);

        String token = jwtService.generateToken(user);
        Thread.sleep(25L);

        assertThrows(ExpiredJwtException.class, () -> jwtService.parseClaims(token));
    }

    @Test
    void parseClaimsRejectsTamperedToken() {
        JwtService jwtService = buildJwtService(VALID_SECRET, 60_000L);
        User user = createUser(9L, "tamper@example.com", Role.ADMIN);

        String token = jwtService.generateToken(user);
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThrows(JwtException.class, () -> jwtService.parseClaims(tampered));
    }

    @Test
    void initRejectsMissingOrShortSecret() {
        JwtProperties emptyProps = new JwtProperties();
        emptyProps.setSecret("");
        JwtService missingSecretService = new JwtService(emptyProps);
        assertThrows(IllegalStateException.class, missingSecretService::init);

        JwtProperties shortProps = new JwtProperties();
        shortProps.setSecret("too-short");
        JwtService shortSecretService = new JwtService(shortProps);
        assertThrows(IllegalStateException.class, shortSecretService::init);
    }

    private static JwtService buildJwtService(String secret, long expirationMs) {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(secret);
        properties.setExpirationMs(expirationMs);
        JwtService service = new JwtService(properties);
        service.init();
        return service;
    }

    private static User createUser(Long id, String email, Role role) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setFullName("Test User");
        user.setEmail(email);
        user.setPasswordHash("hashed");
        user.setRole(role);
        user.setActive(true);
        return user;
    }
}
