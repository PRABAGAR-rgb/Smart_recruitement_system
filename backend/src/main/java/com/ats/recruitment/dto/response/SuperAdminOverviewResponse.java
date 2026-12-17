package com.ats.recruitment.dto.response;

import java.util.List;

/**
 * Platform-wide counts and recent activity for the Super Admin dashboard.
 */
public record SuperAdminOverviewResponse(
        long totalCompanies,
        long pendingCompanies,
        long approvedCompanies,
        long rejectedCompanies,
        long suspendedCompanies,
        long totalUsers,
        long activeUsers,
        long superAdminCount,
        long companyAdminCount,
        long recruiterCount,
        long candidateCount,
        long totalJobs,
        long openJobs,
        long reportedJobs,
        long hiddenJobs,
        long totalApplications,
        long hiredApplications,
        List<AuditLogResponse> recentAuditEvents
) {
}
