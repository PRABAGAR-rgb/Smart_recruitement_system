package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VerifyEmailChangeRequest(
        @NotBlank(message = "Verification code is required")
        @Size(min = 6, max = 12, message = "Enter the 6-digit verification code")
        String code
) {
}
