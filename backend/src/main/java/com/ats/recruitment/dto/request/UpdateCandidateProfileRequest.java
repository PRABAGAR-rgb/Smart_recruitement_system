package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Request payload for updating a candidate's own profile, qualifications, and skills.
 */
public record UpdateCandidateProfileRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
        String fullName,

        @Size(max = 30, message = "Phone must not exceed 30 characters")
        String phone,

        @Size(max = 150, message = "Location must not exceed 150 characters")
        String location,

        @Size(max = 200, message = "Headline must not exceed 200 characters")
        String headline,

        @Size(max = 4000, message = "Summary must not exceed 4000 characters")
        String summary,

        @Min(value = 0, message = "Years of experience cannot be negative")
        @Max(value = 70, message = "Years of experience must be realistic")
        Integer yearsOfExperience,

        @Size(max = 1000, message = "Education must not exceed 1000 characters")
        String education,

        @Size(max = 1000, message = "Certifications must not exceed 1000 characters")
        String certifications,

        List<@Size(max = 80, message = "Skill name must not exceed 80 characters") String> skills,

        @Size(max = 255, message = "LinkedIn URL must not exceed 255 characters")
        String linkedinUrl,

        @Size(max = 255, message = "Portfolio URL must not exceed 255 characters")
        String portfolioUrl
) {
}
