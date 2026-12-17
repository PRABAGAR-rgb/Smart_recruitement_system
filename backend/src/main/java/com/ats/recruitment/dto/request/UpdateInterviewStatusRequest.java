package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.InterviewStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Payload for updating an assigned interview's execution status (e.g. IN_PROGRESS or COMPLETED).
 */
public record UpdateInterviewStatusRequest(
        @NotNull(message = "Interview status is required")
        InterviewStatus status,

        @Size(max = 500, message = "Note must not exceed 500 characters")
        String note
) {
}
