package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Payload for adding a non-sensitive onboarding checklist task.
 */
public record CreateOnboardingTaskRequest(
        @NotBlank(message = "Task title is required")
        @Size(min = 2, max = 160, message = "Task title must be between 2 and 160 characters")
        String title,

        @Size(max = 2000, message = "Task description must not exceed 2000 characters")
        String description,

        Long ownerUserId,

        @Size(max = 100, message = "Owner label must not exceed 100 characters")
        String ownerLabel,

        LocalDate dueDate,

        boolean candidateVisible
) {
}
