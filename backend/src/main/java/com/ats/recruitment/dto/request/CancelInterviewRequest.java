package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.Size;

/**
 * Payload for cancelling a scheduled interview.
 */
public record CancelInterviewRequest(
        @Size(max = 500, message = "Cancellation reason must not exceed 500 characters")
        String reason
) {
}
