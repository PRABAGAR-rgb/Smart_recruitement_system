package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.InvitationStatus;
import com.ats.recruitment.entity.Role;

import java.time.LocalDateTime;
import java.util.List;

public record CompanyTeamAccessResponse(
        Long companyId,
        String companyName,
        List<CompanyTeamMemberItem> members,
        List<CompanyInvitationItem> invitations,
        List<TeamAuditLogItem> auditLogs
) {
    public record CompanyTeamMemberItem(
            Long userId,
            String fullName,
            String email,
            Role role,
            boolean active,
            String accountStatus,
            String invitationStatus,
            long assignedJobsCount,
            LocalDateTime createdAt
    ) {
    }

    public record CompanyInvitationItem(
            Long id,
            String email,
            String fullName,
            Role role,
            InvitationStatus status,
            String token,
            String invitedByName,
            LocalDateTime expiresAt,
            LocalDateTime createdAt
    ) {
    }

    public record TeamAuditLogItem(
            Long id,
            String action,
            String actorEmail,
            String actorRole,
            String summary,
            LocalDateTime createdAt
    ) {
    }
}
