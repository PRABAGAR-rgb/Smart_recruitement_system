package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.CompanyApprovalStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Payload for approving or rejecting a company registration as Super Admin.
 */
public record CompanyApprovalRequest(
        @NotNull(message = "Approval status is required")
        CompanyApprovalStatus approvalStatus,

        @Size(max = 500, message = "Moderation note must not exceed 500 characters")
        String note
) {
}
