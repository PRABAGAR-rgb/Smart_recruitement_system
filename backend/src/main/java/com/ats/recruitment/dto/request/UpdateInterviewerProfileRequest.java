package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for updating an interviewer's profile details.
 */
public record UpdateInterviewerProfileRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
        String fullName,

        @Size(max = 30, message = "Phone must not exceed 30 characters")
        String phone,

        @Size(max = 120, message = "Designation must not exceed 120 characters")
        String designation,

        @Size(max = 100, message = "Department must not exceed 100 characters")
        String department,

        @Size(max = 255, message = "Specialization must not exceed 255 characters")
        String specialization,

        @Min(value = 0, message = "Years of experience cannot be negative")
        @Max(value = 70, message = "Years of experience must be realistic")
        Integer yearsOfExperience,

        @Size(max = 4000, message = "Bio must not exceed 4000 characters")
        String bio
) {
}
