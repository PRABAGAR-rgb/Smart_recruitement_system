package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.JobStatus;

import java.time.LocalDateTime;

/**
 * Lightweight application count and status summary for a job opening.
 */
public record JobApplicationCountResponse(
        Long jobId,
        String jobTitle,
        JobStatus status,
        long applicationCount,
        LocalDateTime publishedAt
) {
}
