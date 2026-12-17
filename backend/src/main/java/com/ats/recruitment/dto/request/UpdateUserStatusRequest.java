package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.NotNull;

/**
 * Admin-only request payload to activate or deactivate a user account.
 */
public record UpdateUserStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active
) {
}
