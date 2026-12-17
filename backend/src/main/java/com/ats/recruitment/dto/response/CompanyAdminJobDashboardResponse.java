package com.ats.recruitment.dto.response;

import java.util.List;

/**
 * KPI summary and recently created jobs for the Company Admin job management dashboard.
 */
public record CompanyAdminJobDashboardResponse(
        CompanySummary company,
        long totalJobs,
        long publishedJobs,
        long draftJobs,
        long pausedJobs,
        long closedJobs,
        long totalApplications,
        List<JobResponse> recentlyCreatedJobs,
        List<String> availableDepartments
) {
}
