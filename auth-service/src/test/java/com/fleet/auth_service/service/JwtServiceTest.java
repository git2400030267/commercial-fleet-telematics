package com.fleet.auth_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Base64;

import org.junit.jupiter.api.Test;

class JwtServiceTest {
    private static final String TEST_SECRET = Base64.getEncoder().encodeToString(
            "review-test-secret-that-is-at-least-32-bytes".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    @Test
    void tokenCarriesUsernameAndNormalizedRole() {
        JwtService jwtService = new JwtService(TEST_SECRET);
        String token = jwtService.generateToken("reviewer", "ROLE_ADMIN");

        assertEquals("reviewer", jwtService.getUsername(token));
        assertEquals("ADMIN", jwtService.getRole(token));
    }

    @Test
    void legacyOrMissingRoleDefaultsToUser() {
        JwtService jwtService = new JwtService(TEST_SECRET);
        String token = jwtService.generateToken("operator", null);

        assertEquals("USER", jwtService.getRole(token));
    }
}
