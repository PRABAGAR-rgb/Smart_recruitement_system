package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.OnboardingTask;
import com.ats.recruitment.entity.OnboardingTaskStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Onboarding checklist task DTO shared appropriately with staff or candidate views.
 */
public record OnboardingTaskResponse(
        Long id,
        String title,
        String description,
        OnboardingTaskStatus status,
        Long ownerUserId,
        String ownerName,
        String ownerLabel,
        LocalDate dueDate,
        LocalDateTime completedAt,
        String completedByName,
        boolean candidateVisible
) {
    public static OnboardingTaskResponse from(OnboardingTask task) {
        return new OnboardingTaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getOwnerUser() != null ? task.getOwnerUser().getId() : null,
                task.getOwnerUser() != null ? task.getOwnerUser().getFullName() : null,
                task.getOwnerLabel(),
                task.getDueDate(),
                task.getCompletedAt(),
                task.getCompletedByUser() != null ? task.getCompletedByUser().getFullName() : null,
                task.isCandidateVisible()
        );
    }
}
