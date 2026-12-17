package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.ApplicationStatusHistory;
import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.WorkMode;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Candidate-facing application DTO. Intentionally excludes all internal recruiter notes,
 * private hiring deliberation reasons, and cover letter text (resume-only flow).
 */
public record CandidateApplicationResponse(
        Long id,
        Long jobId,
        String jobTitle,
        String department,
        String companyName,
        String location,
        EmploymentType employmentType,
        WorkMode workMode,
        JobStatus jobStatus,
        LocalDate applicationDeadline,
        String status,
        boolean withdrawable,
        Long resumeId,
        String resumeFileName,
        LocalDateTime appliedAt,
        LocalDateTime updatedAt,
        List<StatusHistoryItem> statusHistory
) {
    private static final Set<String> NON_WITHDRAWABLE_STAGES = Set.of(
            "WITHDRAWN", "REJECTED", "HIRED", "OFFER", "DECLINED"
    );

    public static boolean isWithdrawableStatus(String status) {
        if (status == null || status.isBlank()) {
            return false;
        }
        return !NON_WITHDRAWABLE_STAGES.contains(status.trim().toUpperCase(Locale.ROOT));
    }

    public record StatusHistoryItem(
            Long id,
            String fromStatus,
            String toStatus,
            LocalDateTime changedAt
    ) {
        public static StatusHistoryItem from(ApplicationStatusHistory history) {
            return new StatusHistoryItem(
                    history.getId(),
                    history.getFromStatus(),
                    history.getToStatus(),
                    history.getChangedAt()
            );
        }
    }

    public static CandidateApplicationResponse from(
            Application application,
            List<ApplicationStatusHistory> history
    ) {
        return new CandidateApplicationResponse(
                application.getId(),
                application.getJob().getId(),
                application.getJob().getTitle(),
                application.getJob().getDepartment(),
                application.getJob().getCompany().getName(),
                application.getJob().getLocation(),
                application.getJob().getEmploymentType(),
                application.getJob().getWorkMode(),
                application.getJob().getStatus(),
                application.getJob().getApplicationDeadline(),
                application.getStatus(),
                isWithdrawableStatus(application.getStatus()),
                application.getResume() != null ? application.getResume().getId() : null,
                application.getResume() != null ? application.getResume().getFileName() : null,
                application.getAppliedAt(),
                application.getUpdatedAt(),
                history.stream()
                        .filter(item -> item.getFromStatus() == null || !item.getFromStatus().equalsIgnoreCase(item.getToStatus()))
                        .map(StatusHistoryItem::from)
                        .toList()
        );
    }
}
