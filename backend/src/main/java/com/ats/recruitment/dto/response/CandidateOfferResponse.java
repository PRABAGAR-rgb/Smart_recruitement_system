package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.CompensationFrequency;
import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.Offer;
import com.ats.recruitment.entity.OfferStatus;
import com.ats.recruitment.entity.WorkMode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Candidate-facing offer DTO. Intentionally excludes internal recruiter notes and staff audit history.
 */
public record CandidateOfferResponse(
        Long id,
        Long applicationId,
        Long jobId,
        String companyName,
        String jobLocation,
        String jobTitle,
        BigDecimal compensationAmount,
        String compensationCurrency,
        CompensationFrequency compensationFrequency,
        EmploymentType employmentType,
        WorkMode workMode,
        LocalDate startDate,
        LocalDate expirationDate,
        String terms,
        String candidateResponseNote,
        OfferStatus status,
        LocalDateTime sentAt,
        LocalDateTime respondedAt,
        LocalDateTime withdrawnAt,
        LocalDateTime expiredAt
) {
    public static CandidateOfferResponse from(Offer offer) {
        return new CandidateOfferResponse(
                offer.getId(),
                offer.getApplication().getId(),
                offer.getApplication().getJob().getId(),
                offer.getApplication().getJob().getCompany().getName(),
                offer.getApplication().getJob().getLocation(),
                offer.getJobTitle(),
                offer.getCompensationAmount(),
                offer.getCompensationCurrency(),
                offer.getCompensationFrequency(),
                offer.getEmploymentType(),
                offer.getWorkMode(),
                offer.getStartDate(),
                offer.getExpirationDate(),
                offer.getTerms(),
                offer.getCandidateResponseNote(),
                offer.getStatus(),
                offer.getSentAt(),
                offer.getRespondedAt(),
                offer.getWithdrawnAt(),
                offer.getExpiredAt()
        );
    }
}
