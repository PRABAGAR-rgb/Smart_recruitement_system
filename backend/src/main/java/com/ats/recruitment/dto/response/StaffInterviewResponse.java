package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.Interview;
import com.ats.recruitment.entity.InterviewFeedback;
import com.ats.recruitment.entity.InterviewHistory;
import com.ats.recruitment.entity.InterviewRoundType;
import com.ats.recruitment.entity.InterviewStatus;
import com.ats.recruitment.entity.InterviewType;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.Resume;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Full staff interview DTO returned to authorized Recruiters, Admins, and assigned Interviewers.
 */
public record StaffInterviewResponse(
        Long id,
        Long applicationId,
        Long jobId,
        String jobTitle,
        String jobDescription,
        String jobDepartment,
        String jobLocation,
        List<String> requiredSkills,
        String companyName,
        String candidateName,
        String candidateEmail,
        String candidateHeadline,
        String candidateLocation,
        Integer candidateYearsOfExperience,
        List<String> candidateSkills,
        Long resumeId,
        String resumeFileName,
        String applicationStatus,
        String title,
        InterviewType interviewType,
        InterviewRoundType roundType,
        Instant scheduledAtUtc,
        String scheduledLocalIso,
        String scheduledDisplay,
        String timeZone,
        Integer durationMinutes,
        String meetingLinkOrLocation,
        String candidateInstructions,
        String internalNotes,
        String cancellationReason,
        InterviewStatus status,
        String scheduledByName,
        List<InterviewerOption> interviewers,
        List<InterviewHistoryResponse> history,
        List<InterviewFeedbackResponse> feedbacks,
        boolean upcoming,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    private static final DateTimeFormatter LOCAL_ISO_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final DateTimeFormatter DISPLAY_FMT =
            DateTimeFormatter.ofPattern("dd-MM-yyyy hh:mm a", Locale.ENGLISH);

    public static ZoneId safeZone(String rawZone) {
        try {
            if (rawZone == null || rawZone.isBlank()) {
                return ZoneId.of("Asia/Kolkata");
            }
            String trimmed = rawZone.trim();
            if ("Asia/Calcutta".equalsIgnoreCase(trimmed) || "Asia/Kolkata".equalsIgnoreCase(trimmed)) {
                return ZoneId.of("Asia/Kolkata");
            }
            return ZoneId.of(trimmed);
        } catch (Exception ex) {
            return ZoneId.of("Asia/Kolkata");
        }
    }

    public static String formatDisplay(ZonedDateTime zoned) {
        String base = zoned.format(DISPLAY_FMT);
        if ("Asia/Kolkata".equals(zoned.getZone().getId())) {
            return base + " IST (UTC+05:30)";
        }
        return base + " (" + zoned.getZone().getId() + ")";
    }

    public static StaffInterviewResponse from(
            Interview interview,
            List<InterviewHistory> history,
            List<InterviewFeedback> feedbacks
    ) {
        return from(interview, history, feedbacks, List.of(), List.of());
    }

    public static StaffInterviewResponse from(
            Interview interview,
            List<InterviewHistory> history,
            List<InterviewFeedback> feedbacks,
            List<String> requiredSkills,
            List<String> candidateSkills
    ) {
        Instant utcInstant = interview.getScheduledAt().toInstant(ZoneOffset.UTC);
        ZoneId zone = safeZone(interview.getTimeZone());
        ZonedDateTime zoned = utcInstant.atZone(zone);
        boolean isUpcoming = utcInstant.isAfter(Instant.now())
                && (interview.getStatus() == InterviewStatus.SCHEDULED
                || interview.getStatus() == InterviewStatus.RESCHEDULED
                || interview.getStatus() == InterviewStatus.IN_PROGRESS);

        Job job = interview.getApplication().getJob();
        Candidate candidate = interview.getApplication().getCandidate();
        Resume resume = interview.getApplication().getResume();

        return new StaffInterviewResponse(
                interview.getId(),
                interview.getApplication().getId(),
                job.getId(),
                job.getTitle(),
                job.getDescription(),
                job.getDepartment(),
                job.getLocation(),
                requiredSkills,
                job.getCompany().getName(),
                candidate.getUser().getFullName(),
                candidate.getUser().getEmail(),
                candidate.getHeadline(),
                candidate.getLocation(),
                candidate.getYearsOfExperience(),
                candidateSkills,
                resume != null ? resume.getId() : null,
                resume != null ? resume.getFileName() : null,
                interview.getApplication().getStatus(),
                interview.getTitle(),
                interview.getInterviewType(),
                interview.getRoundType() != null ? interview.getRoundType() : InterviewRoundType.TECHNICAL,
                utcInstant,
                zoned.format(LOCAL_ISO_FMT),
                formatDisplay(zoned),
                zone.getId(),
                interview.getDurationMinutes(),
                interview.getMeetingLinkOrLocation(),
                interview.getCandidateInstructions(),
                interview.getInternalNotes(),
                interview.getCancellationReason(),
                interview.getStatus(),
                interview.getScheduledByUser().getFullName(),
                interview.getInterviewers().stream().map(ii -> InterviewerOption.from(ii.getUser())).toList(),
                history.stream().map(InterviewHistoryResponse::from).toList(),
                feedbacks.stream().map(InterviewFeedbackResponse::from).toList(),
                isUpcoming,
                interview.getCreatedAt(),
                interview.getUpdatedAt()
        );
    }
}
