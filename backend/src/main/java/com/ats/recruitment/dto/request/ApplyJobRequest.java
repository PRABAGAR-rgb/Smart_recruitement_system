package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.NotNull;

/**
 * Resume-only job application request payload.
 * Uses the selected resumeId or the candidate's primary resume on file.
 */
public record ApplyJobRequest(
        @NotNull(message = "Job ID is required")
        Long jobId,

        Long resumeId
) {
}
