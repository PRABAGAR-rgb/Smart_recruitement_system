package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.AccountDeletionStatus;

import java.time.LocalDateTime;

public record AccountDeletionStatusResponse(
        boolean hasPending,
        String verifiedEmail,
        AccountDeletionStatus status,
        LocalDateTime expiresAt,
        String emailNotificationStatus,
        String emailNotificationMessage,
        RecruiterApplicationResponse.EmailDiagnostics emailDiagnostics
) {
    public AccountDeletionStatusResponse(
            boolean hasPending,
            String verifiedEmail,
            AccountDeletionStatus status,
            LocalDateTime expiresAt
    ) {
        this(hasPending, verifiedEmail, status, expiresAt, null, null, null);
    }
}
