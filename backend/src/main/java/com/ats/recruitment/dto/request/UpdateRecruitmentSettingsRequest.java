package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.InterviewType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * System-wide configurable recruitment workflow settings payload.
 */
public record UpdateRecruitmentSettingsRequest(
        @NotEmpty(message = "At least the core pipeline stages must be configured")
        List<@NotBlank(message = "Pipeline stage names cannot be blank") String> pipelineStages,

        @NotEmpty(message = "At least one interview type must remain enabled")
        List<@NotNull(message = "Interview type cannot be null") InterviewType> enabledInterviewTypes,

        @NotEmpty(message = "At least one onboarding task template is required")
        List<@Valid OnboardingTemplateDto> onboardingTaskTemplates
) {
}
