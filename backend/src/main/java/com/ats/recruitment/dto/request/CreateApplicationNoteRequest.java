package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Recruiter/Admin request to add a private internal note to an application.
 */
public record CreateApplicationNoteRequest(
        @NotBlank(message = "Note content is required")
        @Size(max = 2000, message = "Note content must not exceed 2000 characters")
        String content
) {
}
