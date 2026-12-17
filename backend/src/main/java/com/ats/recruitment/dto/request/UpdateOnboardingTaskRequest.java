package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.OnboardingTaskStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Payload for updating an onboarding task's status, assignee, or due date.
 */
public record UpdateOnboardingTaskRequest(
        @NotNull(message = "Task status is required")
        OnboardingTaskStatus status,

        Long ownerUserId,

        @Size(max = 100, message = "Owner label must not exceed 100 characters")
        String ownerLabel,

        LocalDate dueDate,

        Boolean candidateVisible
) {
}
