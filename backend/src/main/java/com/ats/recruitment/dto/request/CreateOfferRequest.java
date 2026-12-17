package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.CompensationFrequency;
import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.WorkMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Payload for creating a draft or ready-to-send job offer for an application.
 */
public record CreateOfferRequest(
        @NotNull(message = "Application ID is required")
        Long applicationId,

        @NotBlank(message = "Offered job title is required")
        @Size(min = 2, max = 160, message = "Offered job title must be between 2 and 160 characters")
        String jobTitle,

        @NotNull(message = "Compensation amount is required")
        @DecimalMin(value = "0.01", message = "Compensation amount must be greater than zero")
        BigDecimal compensationAmount,

        @NotBlank(message = "Currency code is required")
        @Pattern(regexp = "^[A-Za-z]{3}$", message = "Currency must be a 3-letter ISO code such as USD or INR")
        String compensationCurrency,

        @NotNull(message = "Compensation frequency is required")
        CompensationFrequency compensationFrequency,

        @NotNull(message = "Employment type is required")
        EmploymentType employmentType,

        WorkMode workMode,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "Expiration date is required")
        LocalDate expirationDate,

        @Size(max = 4000, message = "Offer terms must not exceed 4000 characters")
        String terms,

        @Size(max = 3000, message = "Internal notes must not exceed 3000 characters")
        String internalNotes,

        boolean sendImmediately
) {
}
