package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.JobModerationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Payload for moderating a reported or problematic job posting as Super Admin.
 */
public record ModerateJobRequest(
        @NotNull(message = "Moderation status is required")
        JobModerationStatus moderationStatus,

        @Size(max = 500, message = "Moderation note must not exceed 500 characters")
        String moderationNote
) {
}
