package com.ats.recruitment.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload for a Company Admin updating their own organization's profile and contact information.
 */
public record UpdateCompanyProfileRequest(
        @NotBlank(message = "Company name is required")
        @Size(min = 2, max = 150, message = "Company name must be between 2 and 150 characters")
        String name,

        @Size(max = 100, message = "Industry must not exceed 100 characters")
        String industry,

        @Size(max = 255, message = "Website URL must not exceed 255 characters")
        String website,

        @Size(max = 150, message = "Location must not exceed 150 characters")
        String location,

        @Email(message = "Provide a valid contact email")
        @Size(max = 160, message = "Contact email must not exceed 160 characters")
        String contactEmail,

        @Size(max = 30, message = "Contact phone must not exceed 30 characters")
        String contactPhone,

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        String description,

        @Size(max = 255, message = "Logo URL must not exceed 255 characters")
        String logoUrl
) {
}
