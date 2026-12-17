package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.InvitationStatus;
import com.ats.recruitment.entity.Role;

import java.time.LocalDateTime;

public record InvitationDetailsResponse(
        String companyName,
        String email,
        String fullName,
        Role role,
        InvitationStatus status,
        LocalDateTime expiresAt
) {
}
