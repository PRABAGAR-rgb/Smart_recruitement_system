package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Support ticket / issue report submitted by a signed-in candidate.
 */
public record CreateSupportTicketRequest(
        @NotBlank(message = "Category is required")
        @Size(max = 50, message = "Category must not exceed 50 characters")
        String category,

        @NotBlank(message = "Subject is required")
        @Size(min = 3, max = 160, message = "Subject must be between 3 and 160 characters")
        String subject,

        @NotBlank(message = "Message is required")
        @Size(min = 10, max = 4000, message = "Message must be between 10 and 4000 characters")
        String message,

        Long relatedJobId
) {
}
