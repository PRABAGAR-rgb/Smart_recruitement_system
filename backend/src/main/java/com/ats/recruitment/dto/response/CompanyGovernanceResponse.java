package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyApprovalStatus;

import java.time.LocalDateTime;

/**
 * Detailed company DTO including contact details, approval state, and platform activity counts.
 */
public record CompanyGovernanceResponse(
        Long id,
        String name,
        String industry,
        String website,
        String location,
        String description,
        String logoUrl,
        String contactEmail,
        String contactPhone,
        CompanyApprovalStatus approvalStatus,
        boolean active,
        String moderationNote,
        LocalDateTime reviewedAt,
        LocalDateTime createdAt,
        long recruitersCount,
        long jobsCount,
        long openJobsCount
) {
    public static CompanyGovernanceResponse from(
            Company company,
            long recruitersCount,
            long jobsCount,
            long openJobsCount
    ) {
        return new CompanyGovernanceResponse(
                company.getId(),
                company.getName(),
                company.getIndustry(),
                company.getWebsite(),
                company.getLocation(),
                company.getDescription(),
                company.getLogoUrl(),
                company.getContactEmail(),
                company.getContactPhone(),
                company.getApprovalStatus(),
                company.isActive(),
                company.getModerationNote(),
                company.getReviewedAt(),
                company.getCreatedAt(),
                recruitersCount,
                jobsCount,
                openJobsCount
        );
    }
}
