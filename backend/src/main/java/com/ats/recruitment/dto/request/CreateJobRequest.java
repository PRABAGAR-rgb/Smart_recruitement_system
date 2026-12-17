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
 * Payload for Company Admin job opening creation.
 */
public record CreateJobRequest(
        @NotBlank(message = "Job title is required")
        @Size(min = 3, max = 160, message = "Job title must be between 3 and 160 characters")
        String title,

        @Size(max = 100, message = "Department must not exceed 100 characters")
        String department,

        @Size(max = 100, message = "Job category must not exceed 100 characters")
        String jobCategory,

        @NotNull(message = "Employment type is required")
        EmploymentType employmentType,

        WorkMode workMode,

        @NotBlank(message = "Job description is required")
        @Size(min = 10, max = 10000, message = "Job description must be between 10 and 10000 characters")
        String description,

        @Size(max = 10000, message = "Job responsibilities must not exceed 10000 characters")
        String responsibilities,

        List<@Size(max = 80, message = "Each skill name must not exceed 80 characters") String> requiredSkills,

        List<@Size(max = 80, message = "Each skill name must not exceed 80 characters") String> preferredSkills,

        @Size(max = 255, message = "Educational qualification must not exceed 255 characters")
        String educationalQualification,

        @Size(max = 60, message = "Experience level must not exceed 60 characters")
        String experienceLevel,

        @Min(value = 0, message = "Minimum experience cannot be negative")
        @Max(value = 60, message = "Minimum experience must be realistic")
        Integer minExperience,

        @Min(value = 0, message = "Maximum experience cannot be negative")
        @Max(value = 60, message = "Maximum experience must be realistic")
        Integer maxExperience,

        @DecimalMin(value = "0.00", message = "Minimum salary cannot be negative")
        BigDecimal minSalary,

        @DecimalMin(value = "0.00", message = "Maximum salary cannot be negative")
        BigDecimal maxSalary,

        SalaryPeriod salaryPeriod,

        @Size(max = 10, message = "Currency code must not exceed 10 characters")
        String currency,

        Boolean salaryNegotiable,

        @Size(max = 150, message = "Location must not exceed 150 characters")
        String location,

        @Size(max = 100, message = "Country must not exceed 100 characters")
        String country,

        @Size(max = 100, message = "State must not exceed 100 characters")
        String state,

        @Size(max = 100, message = "City must not exceed 100 characters")
        String city,

        @Size(max = 255, message = "Office location must not exceed 255 characters")
        String officeLocation,

        @Min(value = 1, message = "Number of vacancies must be at least 1")
        @Max(value = 1000, message = "Number of vacancies cannot exceed 1000")
        Integer vacancies,

        LocalDate applicationDeadline,

        @Size(max = 150, message = "Hiring manager must not exceed 150 characters")
        String hiringManager,

        List<Long> assignedRecruiterIds,

        List<Long> assignedInterviewerIds,

        @Size(max = 4000, message = "Interview rounds details must not exceed 4000 characters")
        String interviewRounds,

        @Size(max = 4000, message = "Application screening criteria must not exceed 4000 characters")
        String screeningCriteria,

        Boolean publishImmediately
) implements CompanyJobPayload {
}
