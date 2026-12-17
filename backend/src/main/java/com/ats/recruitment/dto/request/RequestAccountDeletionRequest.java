package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.NotBlank;

public record RequestAccountDeletionRequest(
        @NotBlank(message = "Current password is required to delete your account")
        String currentPassword,

        @NotBlank(message = "Please type DELETE to confirm account deletion")
        String confirmationText
) {
}
