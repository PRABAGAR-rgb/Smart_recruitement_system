package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.OnboardingHandoff;
import com.ats.recruitment.entity.OnboardingStatus;
import com.ats.recruitment.entity.OnboardingTask;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Staff response DTO for onboarding handoffs and full task tracking.
 */
public record StaffOnboardingHandoffResponse(
        Long id,
        Long offerId,
        Long applicationId,
        Long jobId,
        String jobTitle,
        String companyName,
        Long candidateId,
        String candidateName,
        String candidateEmail,
        Long handoffOwnerUserId,
        String handoffOwnerName,
        OnboardingStatus status,
        LocalDate targetStartDate,
        String candidateWelcomeMessage,
        String summaryNotes,
        LocalDateTime completedAt,
        LocalDateTime createdAt,
        List<OnboardingTaskResponse> tasks
) {
    public static StaffOnboardingHandoffResponse from(
            OnboardingHandoff handoff,
            List<OnboardingTask> tasks
    ) {
        return new StaffOnboardingHandoffResponse(
                handoff.getId(),
                handoff.getOffer().getId(),
                handoff.getApplication().getId(),
                handoff.getJob().getId(),
                handoff.getOffer().getJobTitle(),
                handoff.getJob().getCompany().getName(),
                handoff.getCandidate().getId(),
                handoff.getCandidate().getUser().getFullName(),
                handoff.getCandidate().getUser().getEmail(),
                handoff.getHandoffOwnerUser() != null ? handoff.getHandoffOwnerUser().getId() : null,
                handoff.getHandoffOwnerUser() != null ? handoff.getHandoffOwnerUser().getFullName() : null,
                handoff.getStatus(),
                handoff.getTargetStartDate(),
                handoff.getCandidateWelcomeMessage(),
                handoff.getSummaryNotes(),
                handoff.getCompletedAt(),
                handoff.getCreatedAt(),
                tasks.stream().map(OnboardingTaskResponse::from).toList()
        );
    }
}
