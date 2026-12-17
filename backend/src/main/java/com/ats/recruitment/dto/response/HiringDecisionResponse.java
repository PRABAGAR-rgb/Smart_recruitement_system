package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.DecisionType;
import com.ats.recruitment.entity.HiringDecision;

import java.time.LocalDateTime;

/**
 * Private staff response DTO representing a formal hiring decision and its internal reason.
 */
public record HiringDecisionResponse(
        Long id,
        Long applicationId,
        DecisionType decisionType,
        String previousStage,
        String resultingStage,
        String internalReason,
        Long decidedByUserId,
        String decidedByName,
        LocalDateTime decidedAt
) {
    public static HiringDecisionResponse from(HiringDecision decision) {
        return new HiringDecisionResponse(
                decision.getId(),
                decision.getApplication().getId(),
                decision.getDecisionType(),
                decision.getPreviousStage(),
                decision.getResultingStage(),
                decision.getInternalReason(),
                decision.getDecidedByUser().getId(),
                decision.getDecidedByUser().getFullName(),
                decision.getDecidedAt()
        );
    }
}
