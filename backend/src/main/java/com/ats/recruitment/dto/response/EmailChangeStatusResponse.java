package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.EmailChangeStatus;

import java.time.LocalDateTime;

public record EmailChangeStatusResponse(
        boolean hasPending,
        String currentEmail,
        String pendingNewEmail,
        EmailChangeStatus status,
        LocalDateTime expiresAt
) {
}
