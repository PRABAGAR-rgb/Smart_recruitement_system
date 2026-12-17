package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Admin-only request payload to provision a user account (including RECRUITER and ADMIN roles).
 */
public record AdminCreateUserRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Please enter a valid email address")
        @Size(max = 160, message = "Email must not exceed 160 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters")
        String password,

        @NotNull(message = "Role is required")
        Role role,

        Long companyId,

        @Size(max = 150, message = "Company name must not exceed 150 characters")
        String companyName,

        @Size(max = 100, message = "Industry must not exceed 100 characters")
        String companyIndustry,

        @Size(max = 150, message = "Company location must not exceed 150 characters")
        String companyLocation,

        @Size(max = 255, message = "Company website must not exceed 255 characters")
        String companyWebsite,

        @Size(max = 120, message = "Job title must not exceed 120 characters")
        String jobTitle,

        @Size(max = 100, message = "Department must not exceed 100 characters")
        String department,

        @Size(max = 30, message = "Phone must not exceed 30 characters")
        String phone
) {
}
