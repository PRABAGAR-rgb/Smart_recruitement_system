package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.NotNull;

public record UpdateCompanyMemberStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active
) {
}
