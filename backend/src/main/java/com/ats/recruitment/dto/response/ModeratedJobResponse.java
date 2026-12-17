package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobModerationStatus;
import com.ats.recruitment.entity.JobStatus;

import java.time.LocalDateTime;

/**
 * Platform job moderation view for Super Admins.
 */
public record ModeratedJobResponse(
        Long id,
        String title,
        String companyName,
        boolean companyActive,
        String recruiterName,
        String location,
        EmploymentType employmentType,
        JobStatus status,
        boolean reported,
        String reportReason,
        LocalDateTime reportedAt,
        JobModerationStatus moderationStatus,
        String moderationNote,
        long applicationCount,
        LocalDateTime createdAt
) {
    public static ModeratedJobResponse from(Job job, long applicationCount) {
        return new ModeratedJobResponse(
                job.getId(),
                job.getTitle(),
                job.getCompany().getName(),
                job.getCompany().isActive(),
                job.getRecruiter() != null ? job.getRecruiter().getUser().getFullName() : "Company Admin",
                job.getLocation(),
                job.getEmploymentType(),
                job.getStatus(),
                job.isReported(),
                job.getReportReason(),
                job.getReportedAt(),
                job.getModerationStatus(),
                job.getModerationNote(),
                applicationCount,
                job.getCreatedAt()
        );
    }
}
