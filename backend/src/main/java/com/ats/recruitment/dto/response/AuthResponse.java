package com.ats.recruitment.dto.response;

/**
 * Authentication response returned on successful login or registration.
 */
public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInMs,
        UserSummary user,
        String emailNotificationStatus,
        String emailNotificationMessage
) {
    public static AuthResponse bearer(String accessToken, long expiresInMs, UserSummary user) {
        return new AuthResponse(accessToken, "Bearer", expiresInMs, user, null, null);
    }

    public static AuthResponse bearer(
            String accessToken,
            long expiresInMs,
            UserSummary user,
            String emailNotificationStatus,
            String emailNotificationMessage
    ) {
        return new AuthResponse(
                accessToken,
                "Bearer",
                expiresInMs,
                user,
                emailNotificationStatus,
                emailNotificationMessage
        );
    }
}
