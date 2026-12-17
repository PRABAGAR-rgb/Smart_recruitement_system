package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Configurable template item used to seed onboarding checklist tasks upon offer acceptance.
 */
public record OnboardingTemplateDto(
        @NotBlank(message = "Task template title is required")
        @Size(min = 2, max = 160, message = "Template title must be between 2 and 160 characters")
        String title,

        @Size(max = 1000, message = "Template description must not exceed 1000 characters")
        String description,

        @NotBlank(message = "Owner label is required")
        @Size(max = 100, message = "Owner label must not exceed 100 characters")
        String ownerLabel,

        @Min(value = 0, message = "Due offset days must be zero or positive")
        @Max(value = 365, message = "Due offset days must not exceed 365")
        int dueOffsetDays,

        boolean candidateVisible
) {
}
