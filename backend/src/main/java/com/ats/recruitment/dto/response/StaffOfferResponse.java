package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.CompensationFrequency;
import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.Offer;
import com.ats.recruitment.entity.OfferHistory;
import com.ats.recruitment.entity.OfferStatus;
import com.ats.recruitment.entity.WorkMode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Staff-facing offer response DTO including private internal notes and audit history.
 */
public record StaffOfferResponse(
        Long id,
        Long applicationId,
        String applicationStatus,
        Long jobId,
        String originalJobTitle,
        String companyName,
        Long candidateId,
        String candidateName,
        String candidateEmail,
        String jobTitle,
        BigDecimal compensationAmount,
        String compensationCurrency,
        CompensationFrequency compensationFrequency,
        EmploymentType employmentType,
        WorkMode workMode,
        LocalDate startDate,
        LocalDate expirationDate,
        String terms,
        String internalNotes,
        String candidateResponseNote,
        OfferStatus status,
        String createdByName,
        String updatedByName,
        LocalDateTime sentAt,
        LocalDateTime respondedAt,
        LocalDateTime withdrawnAt,
        LocalDateTime expiredAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<OfferHistoryResponse> history
) {
    public static StaffOfferResponse from(Offer offer, List<OfferHistory> history) {
        return new StaffOfferResponse(
                offer.getId(),
                offer.getApplication().getId(),
                offer.getApplication().getStatus(),
                offer.getApplication().getJob().getId(),
                offer.getApplication().getJob().getTitle(),
                offer.getApplication().getJob().getCompany().getName(),
                offer.getApplication().getCandidate().getId(),
                offer.getApplication().getCandidate().getUser().getFullName(),
                offer.getApplication().getCandidate().getUser().getEmail(),
                offer.getJobTitle(),
                offer.getCompensationAmount(),
                offer.getCompensationCurrency(),
                offer.getCompensationFrequency(),
                offer.getEmploymentType(),
                offer.getWorkMode(),
                offer.getStartDate(),
                offer.getExpirationDate(),
                offer.getTerms(),
                offer.getInternalNotes(),
                offer.getCandidateResponseNote(),
                offer.getStatus(),
                offer.getCreatedByUser().getFullName(),
                offer.getUpdatedByUser().getFullName(),
                offer.getSentAt(),
                offer.getRespondedAt(),
                offer.getWithdrawnAt(),
                offer.getExpiredAt(),
                offer.getCreatedAt(),
                offer.getUpdatedAt(),
                history.stream().map(OfferHistoryResponse::from).toList()
        );
    }
}
