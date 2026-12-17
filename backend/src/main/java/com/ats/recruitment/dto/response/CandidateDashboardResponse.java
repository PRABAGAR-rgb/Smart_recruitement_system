package com.ats.recruitment.dto.response;

import java.util.List;

/**
 * Live candidate dashboard summary containing application counts, upcoming interviews,
 * saved jobs, resume readiness, unread notifications, and actionable pending items.
 */
public record CandidateDashboardResponse(
        long totalApplications,
        long activeApplications,
        long upcomingInterviewsCount,
        long savedJobsCount,
        long unreadNotificationsCount,
        long resumesCount,
        boolean hasPrimaryResume,
        boolean profileComplete,
        List<PendingActionItem> pendingActions,
        List<CandidateApplicationResponse> recentApplications,
        List<CandidateInterviewResponse> upcomingInterviews
) {
    public record PendingActionItem(
            String key,
            String title,
            String description,
            String actionLabel,
            String targetPath,
            String severity
    ) {
    }
}
