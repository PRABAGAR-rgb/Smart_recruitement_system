package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.OnboardingHandoff;
import com.ats.recruitment.entity.OnboardingStatus;
import com.ats.recruitment.entity.OnboardingTask;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Candidate-facing onboarding summary. Excludes internal summary notes and staff-only tasks.
 */
public record CandidateOnboardingResponse(
        Long id,
        Long offerId,
        Long jobId,
        String jobTitle,
        String companyName,
        OnboardingStatus status,
        LocalDate targetStartDate,
        String candidateWelcomeMessage,
        LocalDateTime completedAt,
        List<OnboardingTaskResponse> tasks
) {
    public static CandidateOnboardingResponse from(
            OnboardingHandoff handoff,
            List<OnboardingTask> tasks
    ) {
        return new CandidateOnboardingResponse(
                handoff.getId(),
                handoff.getOffer().getId(),
                handoff.getJob().getId(),
                handoff.getOffer().getJobTitle(),
                handoff.getJob().getCompany().getName(),
                handoff.getStatus(),
                handoff.getTargetStartDate(),
                handoff.getCandidateWelcomeMessage(),
                handoff.getCompletedAt(),
                tasks.stream()
                        .filter(OnboardingTask::isCandidateVisible)
                        .map(OnboardingTaskResponse::from)
                        .toList()
        );
    }
}
