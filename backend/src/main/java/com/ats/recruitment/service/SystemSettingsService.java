package com.ats.recruitment.service;

import com.ats.recruitment.config.OnboardingProperties;
import com.ats.recruitment.config.PipelineProperties;
import com.ats.recruitment.dto.request.OnboardingTemplateDto;
import com.ats.recruitment.dto.request.UpdateRecruitmentSettingsRequest;
import com.ats.recruitment.dto.response.RecruitmentSettingsResponse;
import com.ats.recruitment.entity.InterviewStatus;
import com.ats.recruitment.entity.InterviewType;
import com.ats.recruitment.entity.RecruitmentSetting;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.InterviewRepository;
import com.ats.recruitment.repository.RecruitmentSettingRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Manages system-wide configurable recruitment settings (pipeline stages, interview types,
 * and onboarding checklist templates) with safety checks protecting existing records.
 */
@Service
public class SystemSettingsService {

    public static final String KEY_PIPELINE_STAGES = "PIPELINE_STAGES";
    public static final String KEY_INTERVIEW_TYPES = "ENABLED_INTERVIEW_TYPES";
    public static final String KEY_ONBOARDING_TEMPLATES = "ONBOARDING_TASK_TEMPLATES";

    private static final List<String> CORE_STAGES = List.of("APPLIED", "INTERVIEW", "OFFER", "HIRED", "REJECTED");
    private static final Pattern STAGE_PATTERN = Pattern.compile("^[A-Z][A-Z0-9_]{1,39}$");
    private static final List<String> PROHIBITED_SENSITIVE_TERMS = List.of(
            "ssn", "social security", "bank account", "routing number",
            "tax form", "w-4", "passport number", "credit card"
    );

    private final RecruitmentSettingRepository settingRepository;
    private final PipelineProperties pipelineProperties;
    private final OnboardingProperties onboardingProperties;
    private final ApplicationRepository applicationRepository;
    private final InterviewRepository interviewRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    public SystemSettingsService(
            RecruitmentSettingRepository settingRepository,
            PipelineProperties pipelineProperties,
            OnboardingProperties onboardingProperties,
            ApplicationRepository applicationRepository,
            InterviewRepository interviewRepository,
            UserRepository userRepository,
            AuditLogService auditLogService,
            ObjectMapper objectMapper
    ) {
        this.settingRepository = settingRepository;
        this.pipelineProperties = pipelineProperties;
        this.onboardingProperties = onboardingProperties;
        this.applicationRepository = applicationRepository;
        this.interviewRepository = interviewRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<String> getPipelineStages() {
        return settingRepository.findById(KEY_PIPELINE_STAGES)
                .map(s -> readList(s.getSettingValue(), new TypeReference<List<String>>() {}, defaultStages()))
                .orElseGet(this::defaultStages);
    }

    @Transactional(readOnly = true)
    public List<InterviewType> getEnabledInterviewTypes() {
        return settingRepository.findById(KEY_INTERVIEW_TYPES)
                .map(s -> readList(s.getSettingValue(), new TypeReference<List<InterviewType>>() {}, defaultInterviewTypes()))
                .orElseGet(this::defaultInterviewTypes);
    }

    @Transactional(readOnly = true)
    public List<OnboardingTemplateDto> getOnboardingTemplates() {
        return settingRepository.findById(KEY_ONBOARDING_TEMPLATES)
                .map(s -> readList(s.getSettingValue(), new TypeReference<List<OnboardingTemplateDto>>() {}, defaultOnboardingTemplates()))
                .orElseGet(this::defaultOnboardingTemplates);
    }

    @Transactional(readOnly = true)
    public RecruitmentSettingsResponse getAdminSettings() {
        List<RecruitmentSetting> all = settingRepository.findAllBy();
        LocalDateTime latestAt = null;
        String latestBy = null;
        for (RecruitmentSetting setting : all) {
            if (latestAt == null || (setting.getUpdatedAt() != null && setting.getUpdatedAt().isAfter(latestAt))) {
                latestAt = setting.getUpdatedAt();
                latestBy = setting.getUpdatedByUser() != null ? setting.getUpdatedByUser().getFullName() : null;
            }
        }

        List<String> inUseStages = applicationRepository.findDistinctStatuses();
        List<InterviewType> inUseTypes = Arrays.stream(InterviewType.values())
                .filter(type -> interviewRepository.existsByInterviewTypeAndStatusIn(
                        type, List.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED)))
                .toList();

        return new RecruitmentSettingsResponse(
                getPipelineStages(),
                getEnabledInterviewTypes(),
                getOnboardingTemplates(),
                CORE_STAGES,
                inUseStages,
                inUseTypes,
                latestAt,
                latestBy
        );
    }

    @Transactional
    public RecruitmentSettingsResponse updateSettings(
            UpdateRecruitmentSettingsRequest request,
            AuthenticatedUser currentUser
    ) {
        List<String> validatedStages = validateStages(request.pipelineStages());
        List<InterviewType> validatedTypes = validateInterviewTypes(request.enabledInterviewTypes());
        List<OnboardingTemplateDto> validatedTemplates = validateTemplates(request.onboardingTaskTemplates());

        User actor = userRepository.findById(currentUser.getId()).orElse(null);
        upsert(KEY_PIPELINE_STAGES, writeJson(validatedStages), actor);
        upsert(KEY_INTERVIEW_TYPES, writeJson(validatedTypes), actor);
        upsert(KEY_ONBOARDING_TEMPLATES, writeJson(validatedTemplates), actor);

        auditLogService.record(
                actor,
                "SETTINGS_UPDATED",
                "SETTINGS",
                null,
                "Updated system recruitment settings ("
                        + validatedStages.size() + " stages, "
                        + validatedTypes.size() + " interview types, "
                        + validatedTemplates.size() + " onboarding templates)"
        );

        return getAdminSettings();
    }

    private List<String> validateStages(List<String> rawStages) {
        Set<String> normalized = new LinkedHashSet<>();
        for (String raw : rawStages) {
            if (raw == null || raw.isBlank()) {
                throw new BadRequestException("Pipeline stages cannot be empty.");
            }
            String clean = raw.trim().toUpperCase(Locale.ROOT);
            if (!STAGE_PATTERN.matcher(clean).matches()) {
                throw new BadRequestException(
                        "Invalid stage name '" + raw + "'. Use 2-40 uppercase letters, digits, or underscores starting with a letter."
                );
            }
            if (!normalized.add(clean)) {
                throw new BadRequestException("Duplicate pipeline stage: " + clean);
            }
        }

        for (String required : CORE_STAGES) {
            if (!normalized.contains(required)) {
                throw new BadRequestException("Core pipeline stage '" + required + "' cannot be removed.");
            }
        }

        List<String> inUse = applicationRepository.findDistinctStatuses();
        for (String usedStage : inUse) {
            if (!normalized.contains(usedStage)) {
                throw new BadRequestException(
                        "Cannot remove pipeline stage '" + usedStage + "' because existing applications currently use it."
                );
            }
        }
        return List.copyOf(normalized);
    }

    private List<InterviewType> validateInterviewTypes(List<InterviewType> rawTypes) {
        Set<InterviewType> unique = new LinkedHashSet<>(rawTypes);
        if (unique.isEmpty()) {
            throw new BadRequestException("At least one interview type must be enabled.");
        }
        for (InterviewType candidateType : InterviewType.values()) {
            if (!unique.contains(candidateType) && interviewRepository.existsByInterviewTypeAndStatusIn(
                    candidateType, List.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED))) {
                throw new BadRequestException(
                        "Cannot disable interview type '" + candidateType.name()
                                + "' while active scheduled/rescheduled interviews use it."
                );
            }
        }
        return List.copyOf(unique);
    }

    private List<OnboardingTemplateDto> validateTemplates(List<OnboardingTemplateDto> templates) {
        List<OnboardingTemplateDto> sanitized = new ArrayList<>();
        for (OnboardingTemplateDto t : templates) {
            String title = t.title().trim();
            String desc = t.description() != null ? t.description().trim() : null;
            String owner = t.ownerLabel().trim();

            String combined = (title + " " + (desc == null ? "" : desc)).toLowerCase(Locale.ROOT);
            for (String blocked : PROHIBITED_SENSITIVE_TERMS) {
                if (combined.contains(blocked)) {
                    throw new BadRequestException(
                            "Onboarding checklist templates must not request sensitive identity, banking, or tax details ('"
                                    + blocked + "')."
                    );
                }
            }
            sanitized.add(new OnboardingTemplateDto(title, desc, owner, t.dueOffsetDays(), t.candidateVisible()));
        }
        return List.copyOf(sanitized);
    }

    private void upsert(String key, String jsonValue, User actor) {
        RecruitmentSetting setting = settingRepository.findById(key).orElseGet(() -> {
            RecruitmentSetting created = new RecruitmentSetting();
            created.setSettingKey(key);
            return created;
        });
        setting.setSettingValue(jsonValue);
        setting.setUpdatedByUser(actor);
        settingRepository.save(setting);
    }

    private List<String> defaultStages() {
        return List.copyOf(pipelineProperties.getStages());
    }

    private List<InterviewType> defaultInterviewTypes() {
        return List.of(InterviewType.ONLINE, InterviewType.ONSITE, InterviewType.PHONE);
    }

    private List<OnboardingTemplateDto> defaultOnboardingTemplates() {
        return onboardingProperties.getDefaultTasks().stream()
                .map(t -> new OnboardingTemplateDto(
                        t.getTitle(),
                        t.getDescription(),
                        t.getOwnerLabel(),
                        t.getDueOffsetDays(),
                        t.isCandidateVisible()
                ))
                .toList();
    }

    private <T> List<T> readList(String json, TypeReference<List<T>> typeRef, List<T> fallback) {
        try {
            List<T> parsed = objectMapper.readValue(json, typeRef);
            return parsed != null && !parsed.isEmpty() ? parsed : fallback;
        } catch (Exception ex) {
            return fallback;
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new BadRequestException("Unable to serialize recruitment settings payload.");
        }
    }
}
