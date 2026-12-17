package com.ats.recruitment.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Company-scoped metrics, company profile, and activity overview for Company Admins.
 */
public record CompanyAdminOverviewResponse(
        CompanyGovernanceResponse company,
        long totalRecruiters,
        long totalJobs,
        long openJobs,
        long totalApplications,
        long hiredApplications,
        BigDecimal averageMatchPercentage,
        List<CompanyRecruiterMemberResponse> recruiters,
        List<CompanyActivityItem> recentActivity
) {
    public record CompanyRecruiterMemberResponse(
            Long recruiterId,
            Long userId,
            String fullName,
            String email,
            String jobTitle,
            String department,
            String phone,
            boolean active,
            long assignedJobsCount
    ) {
    }

    public record CompanyActivityItem(
            Long applicationId,
            Long jobId,
            String jobTitle,
            String candidateName,
            String fromStatus,
            String toStatus,
            LocalDateTime changedAt
    ) {
    }
}
