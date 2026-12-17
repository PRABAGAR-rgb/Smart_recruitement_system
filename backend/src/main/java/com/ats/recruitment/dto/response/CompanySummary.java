package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Company;

/**
 * Company summary DTO for recruiter and admin views.
 */
public record CompanySummary(
        Long id,
        String name,
        String industry,
        String website,
        String location
) {
    public static CompanySummary from(Company company) {
        return new CompanySummary(
                company.getId(),
                company.getName(),
                company.getIndustry(),
                company.getWebsite(),
                company.getLocation()
        );
    }
}
