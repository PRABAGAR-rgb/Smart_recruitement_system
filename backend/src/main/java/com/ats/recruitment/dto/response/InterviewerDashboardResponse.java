package com.ats.recruitment.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Aggregated workspace KPIs, today's schedule, and recent interview activities for an Interviewer.
 */
public record InterviewerDashboardResponse(
        long totalAssigned,
        long upcomingCount,
        long completedCount,
        long pendingFeedbackCount,
        List<StaffInterviewResponse> todaysInterviews,
        List<RecentActivityItem> recentActivities
) {
    public record RecentActivityItem(
            Long interviewId,
            String interviewTitle,
            String candidateName,
            String jobTitle,
            String action,
            String detail,
            String actorName,
            LocalDateTime occurredAt
    ) {
    }
}
