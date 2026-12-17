package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.InterviewHistory;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * Timestamped change entry for an interview round.
 */
public record InterviewHistoryResponse(
        Long id,
        String action,
        Instant previousScheduledAtUtc,
        Instant newScheduledAtUtc,
        String previousTimeZone,
        String newTimeZone,
        String reason,
        String changedByName,
        LocalDateTime changedAt
) {
    public static InterviewHistoryResponse from(InterviewHistory history) {
        return new InterviewHistoryResponse(
                history.getId(),
                history.getAction(),
                history.getPreviousScheduledAt() != null
                        ? history.getPreviousScheduledAt().toInstant(ZoneOffset.UTC)
                        : null,
                history.getNewScheduledAt() != null
                        ? history.getNewScheduledAt().toInstant(ZoneOffset.UTC)
                        : null,
                history.getPreviousTimeZone(),
                history.getNewTimeZone(),
                history.getReason(),
                history.getChangedByUser().getFullName(),
                history.getChangedAt()
        );
    }
}
