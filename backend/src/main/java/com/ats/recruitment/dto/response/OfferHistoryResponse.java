package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.OfferHistory;
import com.ats.recruitment.entity.OfferStatus;

import java.time.LocalDateTime;

/**
 * Audit trail entry for offer status changes and edits.
 */
public record OfferHistoryResponse(
        Long id,
        OfferStatus fromStatus,
        OfferStatus toStatus,
        String note,
        Long changedByUserId,
        String changedByName,
        LocalDateTime changedAt
) {
    public static OfferHistoryResponse from(OfferHistory history) {
        return new OfferHistoryResponse(
                history.getId(),
                history.getFromStatus(),
                history.getToStatus(),
                history.getNote(),
                history.getChangedByUser().getId(),
                history.getChangedByUser().getFullName(),
                history.getChangedAt()
        );
    }
}
