package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.NotNull;

/**
 * Payload for assigning an in-company recruiter to a company job opening.
 */
public record AssignJobRecruiterRequest(
        @NotNull(message = "Recruiter ID is required")
        Long recruiterId
) {
}
