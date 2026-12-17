package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.Role;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Payload for updating a user's RBAC role from the admin console.
 */
public record UpdateUserRoleRequest(
        @NotNull(message = "Target role is required")
        Role role,

        Long companyId,

        @Size(max = 150, message = "Company name must not exceed 150 characters")
        String companyName,

        @Size(max = 120, message = "Job title must not exceed 120 characters")
        String jobTitle,

        @Size(max = 100, message = "Department must not exceed 100 characters")
        String department
) {
}
