package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.SalaryPeriod;
import com.ats.recruitment.entity.WorkMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Payload for creating or editing a Recruiter/HR or managed job opening.
 * Trailing fields default to null for backward compatibility with legacy callers.
 */
public record JobUpsertRequest(
        @NotBlank(message = "Job title is required")
        @Size(min = 3, max = 160, message = "Job title must be between 3 and 160 characters")
        String title,

        @NotBlank(message = "Job description is required")
        @Size(min = 10, max = 10000, message = "Job description must be between 10 and 10000 characters")
        String description,

        @Size(max = 100, message = "Department must not exceed 100 characters")
        String department,

        @NotBlank(message = "Location is required")
        @Size(max = 150, message = "Location must not exceed 150 characters")
        String location,

        @NotNull(message = "Employment type is required")
        EmploymentType employmentType,

        WorkMode workMode,

        @DecimalMin(value = "0.00", message = "Minimum salary cannot be negative")
        BigDecimal minSalary,

        @DecimalMin(value = "0.00", message = "Maximum salary cannot be negative")
        BigDecimal maxSalary,

        @Min(value = 0, message = "Minimum experience cannot be negative")
        @Max(value = 60, message = "Minimum experience must be realistic")
        Integer minExperience,

        List<@Size(max = 80, message = "Each skill name must not exceed 80 characters") String> requiredSkills,

        LocalDate applicationDeadline,

        Boolean publishImmediately,

        Long recruiterId,

        @Size(max = 10000, message = "Responsibilities must not exceed 10000 characters")
        String responsibilities,

        @Size(max = 5000, message = "Benefits must not exceed 5000 characters")
        String benefits,

        @Size(max = 5000, message = "Qualifications must not exceed 5000 characters")
        String qualifications,

        @Size(max = 60, message = "Experience level must not exceed 60 characters")
        String experienceLevel,

        @Min(value = 0, message = "Maximum experience cannot be negative")
        @Max(value = 60, message = "Maximum experience must be realistic")
        Integer maxExperience,

        List<@Size(max = 80, message = "Each skill name must not exceed 80 characters") String> preferredSkills,

        @Min(value = 1, message = "Headcount must be at least 1")
        @Max(value = 1000, message = "Headcount cannot exceed 1000")
        Integer headcount,

        @Size(max = 150, message = "Hiring manager name must not exceed 150 characters")
        String hiringManager,

        @Size(max = 10, message = "Currency code must not exceed 10 characters")
        String currency,

        SalaryPeriod salaryPeriod,

        Boolean salaryNegotiable,

        LocalDate openingDate,

        List<@Size(max = 500, message = "Each screening question must not exceed 500 characters") String> screeningQuestions,

        List<@Size(max = 120, message = "Each required document name must not exceed 120 characters") String> requiredDocuments,

        List<Long> assignedRecruiterIds,

        List<Long> assignedInterviewerIds,

        Boolean submitForApproval
) {
}
