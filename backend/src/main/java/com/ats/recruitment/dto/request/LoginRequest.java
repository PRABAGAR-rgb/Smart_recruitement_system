package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

/**
 * Login request supporting either username or email identifier alongside password.
 */
public record LoginRequest(
        String identifier,

        String username,

        String email,

        @NotBlank(message = "Password is required")
        String password
) {
    public String resolvedIdentifier() {
        if (identifier != null && !identifier.isBlank()) {
            return identifier.trim();
        }
        if (username != null && !username.isBlank()) {
            return username.trim();
        }
        if (email != null && !email.isBlank()) {
            return email.trim();
        }
        return "";
    }

    @AssertTrue(message = "Username or email is required")
    public boolean isIdentifierPresent() {
        return !resolvedIdentifier().isBlank();
    }
}
