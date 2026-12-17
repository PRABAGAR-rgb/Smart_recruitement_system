package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.Role;
import jakarta.validation.constraints.NotNull;

public record UpdateCompanyMemberRoleRequest(
        @NotNull(message = "Role is required")
        Role role
) {
}
