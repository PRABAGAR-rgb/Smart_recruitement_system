package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobModerationStatus;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.SavedJob;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Saved job bookmark DTO wrapping the job opening details, live availability state,
 * and whether the signed-in candidate has already applied.
 */
public record SavedJobResponse(
        Long id,
        LocalDateTime savedAt,
        boolean available,
        String availabilityStatus,
        String availabilityMessage,
        boolean alreadyApplied,
        Long applicationId,
        String applicationStatus,
        JobResponse job
) {
    public static SavedJobResponse from(SavedJob savedJob) {
        return from(savedJob, null);
    }

    public static SavedJobResponse from(SavedJob savedJob, Application existingApplication) {
        Job job = savedJob.getJob();
        Availability availability = resolveAvailability(job);
        return new SavedJobResponse(
                savedJob.getId(),
                savedJob.getCreatedAt(),
                availability.available(),
                availability.status(),
                availability.message(),
                existingApplication != null,
                existingApplication != null ? existingApplication.getId() : null,
                existingApplication != null ? existingApplication.getStatus() : null,
                JobResponse.from(job, 0L)
        );
    }

    private static Availability resolveAvailability(Job job) {
        if (job == null) {
            return new Availability(false, "UNAVAILABLE", "This job listing is no longer available.");
        }
        if (!job.getCompany().isActive()
                || job.getCompany().getApprovalStatus() != CompanyApprovalStatus.APPROVED
                || job.getModerationStatus() == JobModerationStatus.HIDDEN_BY_ADMIN) {
            return new Availability(false, "UNAVAILABLE", "This job listing has been removed or unpublished.");
        }
        if (job.getStatus() == JobStatus.CLOSED || job.getStatus() == JobStatus.FILLED) {
            return new Availability(false, "CLOSED", "This job opening is closed.");
        }
        if (job.getStatus() != JobStatus.OPEN) {
            return new Availability(false, "UNAVAILABLE", "This job opening is currently unavailable.");
        }
        if (job.getApplicationDeadline() != null && job.getApplicationDeadline().isBefore(LocalDate.now())) {
            return new Availability(false, "EXPIRED", "The application deadline has passed.");
        }
        return new Availability(true, "AVAILABLE", null);
    }

    private record Availability(boolean available, String status, String message) {
    }
}
