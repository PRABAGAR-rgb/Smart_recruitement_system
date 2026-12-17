package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Payload for updating onboarding handoff metadata (start date, owner, welcome message, staff notes).
 */
public record UpdateOnboardingHandoffRequest(
        @NotNull(message = "Target start date is required")
        LocalDate targetStartDate,

        Long handoffOwnerUserId,

        @Size(max = 2000, message = "Candidate welcome message must not exceed 2000 characters")
        String candidateWelcomeMessage,

        @Size(max = 3000, message = "Internal summary notes must not exceed 3000 characters")
        String summaryNotes
) {
}
