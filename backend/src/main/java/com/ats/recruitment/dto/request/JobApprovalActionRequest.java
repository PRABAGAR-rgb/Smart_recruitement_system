package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.Size;

public record JobApprovalActionRequest(
        @Size(max = 2000, message = "Review comment must be at most 2000 characters")
        String comment
) {
}
