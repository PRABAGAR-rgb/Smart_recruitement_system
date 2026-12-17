package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.SupportTicket;

import java.time.LocalDateTime;

/**
 * Candidate-facing support ticket / issue report DTO.
 */
public record SupportTicketResponse(
        Long id,
        String category,
        String subject,
        String message,
        Long relatedJobId,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static SupportTicketResponse from(SupportTicket ticket) {
        return new SupportTicketResponse(
                ticket.getId(),
                ticket.getCategory(),
                ticket.getSubject(),
                ticket.getMessage(),
                ticket.getRelatedJobId(),
                ticket.getStatus(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt()
        );
    }
}
