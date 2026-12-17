package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ConfirmAccountDeletionRequest(
        @NotBlank(message = "Confirmation code is required")
        @Pattern(regexp = "^\\d{6}$", message = "Confirmation code must be a 6-digit number")
        String code
) {
}
