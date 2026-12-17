package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RequestEmailChangeRequest(
        @NotBlank(message = "New email address is required")
        @Email(message = "Enter a valid email address")
        @Size(max = 160)
        String newEmail
) {
}
