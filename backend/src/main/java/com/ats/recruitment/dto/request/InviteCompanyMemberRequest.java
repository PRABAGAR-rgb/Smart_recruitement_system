package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InviteCompanyMemberRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email address")
        @Size(max = 160)
        String email,

        @Size(max = 120)
        String fullName,

        @NotNull(message = "Role is required")
        Role role
) {
}
