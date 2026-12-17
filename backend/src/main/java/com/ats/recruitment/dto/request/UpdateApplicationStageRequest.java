package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Recruiter/Admin request to transition an application to a configured pipeline stage.
 */
public record UpdateApplicationStageRequest(
        @NotBlank(message = "Target stage is required")
        String stage,

        @Size(max = 2000, message = "Internal note must not exceed 2000 characters")
        String internalNote,

        Boolean notifyCandidate
) {
    public UpdateApplicationStageRequest(String stage, String internalNote) {
        this(stage, internalNote, Boolean.TRUE);
    }

    public boolean shouldNotifyCandidate() {
        return notifyCandidate == null || notifyCandidate;
    }
}
