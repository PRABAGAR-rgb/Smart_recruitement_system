package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobApprovalHistory;
import com.ats.recruitment.entity.JobSkill;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.SalaryPeriod;
import com.ats.recruitment.entity.WorkMode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import tools.jackson.databind.ObjectMapper;

/**
 * Job details DTO for public job discovery, recruiter job management, and Company Admin job management.
 */
public record JobResponse(
        Long id,
        String title,
        String description,
        String department,
        String location,
        EmploymentType employmentType,
        WorkMode workMode,
        BigDecimal minSalary,
        BigDecimal maxSalary,
        Integer minExperience,
        JobStatus status,
        LocalDate applicationDeadline,
        List<String> requiredSkills,
        CompanySummary company,
        String recruiterName,
        long applicationCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String responsibilities,
        String jobCategory,
        String country,
        String state,
        String city,
        String officeLocation,
        SalaryPeriod salaryPeriod,
        String currency,
        boolean salaryNegotiable,
        String educationalQualification,
        String experienceLevel,
        Integer maxExperience,
        Integer vacancies,
        String hiringManager,
        Long recruiterId,
        List<Long> assignedRecruiterIds,
        List<Long> assignedInterviewerIds,
        String interviewRounds,
        String screeningCriteria,
        List<String> preferredSkills,
        LocalDateTime publishedAt,
        String benefits,
        String qualifications,
        LocalDate openingDate,
        List<String> screeningQuestions,
        List<String> requiredDocuments,
        LocalDateTime submittedForApprovalAt,
        String submittedByName,
        LocalDateTime reviewedAt,
        String reviewedByName,
        String reviewDecision,
        String reviewComments,
        List<JobApprovalHistoryItem> approvalHistory
) {
    public record JobApprovalHistoryItem(
            Long id,
            String action,
            JobStatus fromStatus,
            JobStatus toStatus,
            String comment,
            String actorName,
            LocalDateTime createdAt
    ) {
        public static JobApprovalHistoryItem from(JobApprovalHistory entry) {
            return new JobApprovalHistoryItem(
                    entry.getId(),
                    entry.getAction(),
                    entry.getFromStatus(),
                    entry.getToStatus(),
                    entry.getComment(),
                    entry.getActorUser() != null ? entry.getActorUser().getFullName() : "System",
                    entry.getCreatedAt()
            );
        }
    }

    private static final ObjectMapper LIST_MAPPER = new ObjectMapper();

    public static JobResponse from(Job job, long applicationCount) {
        return from(job, applicationCount, List.of());
    }

    public static JobResponse from(Job job, long applicationCount, List<JobApprovalHistory> history) {
        List<String> required = job.getJobSkills().stream()
                .filter(JobSkill::isRequired)
                .map(js -> js.getSkill().getName())
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();

        List<String> preferred = job.getJobSkills().stream()
                .filter(js -> !js.isRequired())
                .map(js -> js.getSkill().getName())
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();

        String recruiterName = job.getRecruiter() != null
                ? job.getRecruiter().getUser().getFullName()
                : "Company Admin";
        Long recruiterId = job.getRecruiter() != null ? job.getRecruiter().getId() : null;

        return new JobResponse(
                job.getId(),
                job.getTitle(),
                job.getDescription(),
                job.getDepartment(),
                job.getLocation(),
                job.getEmploymentType(),
                job.getWorkMode(),
                job.getMinSalary(),
                job.getMaxSalary(),
                job.getMinExperience(),
                job.getStatus(),
                job.getApplicationDeadline(),
                required,
                CompanySummary.from(job.getCompany()),
                recruiterName,
                applicationCount,
                job.getCreatedAt(),
                job.getUpdatedAt(),
                job.getResponsibilities(),
                job.getJobCategory(),
                job.getCountry(),
                job.getState(),
                job.getCity(),
                job.getOfficeLocation(),
                job.getSalaryPeriod() != null ? job.getSalaryPeriod() : SalaryPeriod.ANNUAL,
                job.getCurrency() != null ? job.getCurrency() : "USD",
                job.isSalaryNegotiable(),
                job.getEducationalQualification(),
                job.getExperienceLevel(),
                job.getMaxExperience(),
                job.getVacancies() != null ? job.getVacancies() : 1,
                job.getHiringManager(),
                recruiterId,
                parseIdList(job.getAssignedRecruiterIds(), recruiterId),
                parseIdList(job.getAssignedInterviewerIds(), null),
                job.getInterviewRounds(),
                job.getScreeningCriteria(),
                preferred,
                job.getPublishedAt(),
                job.getBenefits(),
                job.getQualifications(),
                job.getOpeningDate(),
                parseStringList(job.getScreeningQuestions()),
                parseStringList(job.getRequiredDocuments()),
                job.getSubmittedForApprovalAt(),
                job.getSubmittedByUser() != null ? job.getSubmittedByUser().getFullName() : null,
                job.getReviewedAt(),
                job.getReviewedByUser() != null ? job.getReviewedByUser().getFullName() : null,
                job.getReviewDecision(),
                job.getReviewComments(),
                history == null ? List.of() : history.stream().map(JobApprovalHistoryItem::from).toList()
        );
    }

    private static List<String> parseStringList(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("[")) {
            try {
                List<?> decoded = LIST_MAPPER.readValue(trimmed, List.class);
                return decoded.stream()
                        .filter(item -> item != null && !item.toString().isBlank())
                        .map(item -> item.toString().trim())
                        .toList();
            } catch (Exception ignored) {
                // Fall back to line-delimited parsing if stored in legacy text format
            }
        }
        return Arrays.stream(trimmed.split("\\r?\\n"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private static List<Long> parseIdList(String csv, Long fallbackId) {
        if (csv != null && !csv.isBlank()) {
            return Arrays.stream(csv.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(s -> {
                        try {
                            return Long.parseLong(s);
                        } catch (NumberFormatException ignored) {
                            return null;
                        }
                    })
                    .filter(id -> id != null && id > 0)
                    .distinct()
                    .toList();
        }
        return fallbackId != null ? List.of(fallbackId) : List.of();
    }
}
