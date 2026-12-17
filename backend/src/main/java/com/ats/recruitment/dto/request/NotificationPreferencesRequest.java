package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.NotNull;

/**
 * Candidate notification preference toggles persisted in the candidate profile.
 */
public record NotificationPreferencesRequest(
        @NotNull(message = "Application update preference is required")
        Boolean notifyApplicationUpdates,

        @NotNull(message = "Interview invitation preference is required")
        Boolean notifyInterviewInvites,

        @NotNull(message = "Recruiter message preference is required")
        Boolean notifyRecruiterMessages
) {
}
