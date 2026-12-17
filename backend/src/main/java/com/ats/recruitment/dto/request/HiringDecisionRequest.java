package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.DecisionType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Payload for recording a formal hiring decision on a managed application.
 */
public record HiringDecisionRequest(
        @NotNull(message = "Decision type is required")
        DecisionType decisionType,

        @Size(max = 3000, message = "Internal decision reason must not exceed 3000 characters")
        String internalReason
) {
}
