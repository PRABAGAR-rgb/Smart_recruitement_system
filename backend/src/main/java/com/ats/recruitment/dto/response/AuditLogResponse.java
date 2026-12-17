package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.AuditLog;

import java.time.LocalDateTime;

/**
 * Admin audit log projection excluding sensitive credential, token, or resume fields.
 */
public record AuditLogResponse(
        Long id,
        Long actorUserId,
        String actorName,
        String actorEmail,
        String actorRole,
        String action,
        String entityType,
        Long entityId,
        String summary,
        LocalDateTime createdAt
) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getActorUser() != null ? log.getActorUser().getId() : null,
                log.getActorUser() != null ? log.getActorUser().getFullName() : "System",
                log.getActorEmail(),
                log.getActorRole(),
                log.getAction(),
                log.getEntityType(),
                log.getEntityId(),
                log.getSummary(),
                log.getCreatedAt()
        );
    }
}
