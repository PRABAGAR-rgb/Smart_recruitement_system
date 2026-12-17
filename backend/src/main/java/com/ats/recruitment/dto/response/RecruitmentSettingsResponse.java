package com.ats.recruitment.dto.response;

import com.ats.recruitment.dto.request.OnboardingTemplateDto;
import com.ats.recruitment.entity.InterviewType;

import java.time.LocalDateTime;
import java.util.List;

/**
 * System-wide recruitment settings returned to authorized administrators.
 */
public record RecruitmentSettingsResponse(
        List<String> pipelineStages,
        List<InterviewType> enabledInterviewTypes,
        List<OnboardingTemplateDto> onboardingTaskTemplates,
        List<String> coreProtectedStages,
        List<String> inUseStages,
        List<InterviewType> inUseInterviewTypes,
        LocalDateTime lastUpdatedAt,
        String lastUpdatedBy
) {
}
