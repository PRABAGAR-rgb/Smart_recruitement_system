package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.JobStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Operational reporting payload covering pipeline volume, time in stage,
 * time to hire, offer acceptance rates, and per-job activity.
 */
public record OperationalReportResponse(
        String scopeLabel,
        LocalDate fromDate,
        LocalDate toDate,
        long totalJobsInScope,
        long openJobsInScope,
        long totalApplications,
        List<PipelineVolumeItem> pipelineVolume,
        List<StageDurationItem> timeInStage,
        TimeToHireSummary timeToHire,
        OfferSummary offers,
        List<JobActivityItem> jobActivity
) {
    public record PipelineVolumeItem(
            String stage,
            long count,
            double percentageOfTotal
    ) {
    }

    public record StageDurationItem(
            String stage,
            long completedTransitions,
            Double averageDays,
            Double minDays,
            Double maxDays
    ) {
    }

    public record TimeToHireSummary(
            long totalHiredApplications,
            long measuredHires,
            Double averageDays,
            Double medianDays,
            Double minDays,
            Double maxDays
    ) {
    }

    public record OfferSummary(
            long totalOffers,
            long draftCount,
            long sentPendingCount,
            long acceptedCount,
            long declinedCount,
            long expiredCount,
            long withdrawnCount,
            long respondedCount,
            long issuedCount,
            Double acceptanceRateRespondedPercent,
            Double acceptanceRateIssuedPercent
    ) {
    }

    public record JobActivityItem(
            Long jobId,
            String title,
            String companyName,
            JobStatus status,
            LocalDateTime createdAt,
            Long daysOpen,
            long applicationsCount,
            long activePipelineCount,
            long interviewsCount,
            long offersIssuedCount,
            long offersAcceptedCount,
            long hiredCount
    ) {
    }
}
