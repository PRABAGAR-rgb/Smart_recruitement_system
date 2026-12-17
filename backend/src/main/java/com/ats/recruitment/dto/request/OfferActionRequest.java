package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.Size;

/**
 * Optional note or reason accompanying an offer lifecycle action (accept, decline, withdraw, expire).
 */
public record OfferActionRequest(
        @Size(max = 500, message = "Note must not exceed 500 characters")
        String note
) {
}
