package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.JobStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Recruiter/Admin analytics report DTO scoped to the caller's authorized jobs.
 */
public record RecruiterAnalyticsResponse(
        long totalJobs,
        long openJobs,
        long draftJobs,
        long closedJobs,
        long archivedJobs,
        long totalApplications,
        long hiredCount,
        long rejectedCount,
        BigDecimal averageMatchScore,
        Double averageTimeToHireDays,
        List<StageCount> applicationsByStage,
        List<TrendPoint> applicationsTrend,
        List<JobMetricItem> jobBreakdown,
        List<ActivityItem> recentActivity
) {
    public record StageCount(String stage, long count) {
    }

    public record TrendPoint(LocalDate date, long count) {
    }

    public record JobMetricItem(
            Long jobId,
            String title,
            JobStatus status,
            long applicationCount,
            long hiredCount,
            BigDecimal averageMatchScore
    ) {
    }

    public record ActivityItem(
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
