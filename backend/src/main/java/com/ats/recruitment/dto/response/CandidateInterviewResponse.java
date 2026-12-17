package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Interview;
import com.ats.recruitment.entity.InterviewStatus;
import com.ats.recruitment.entity.InterviewType;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

/**
 * Candidate-facing interview DTO. Intentionally excludes all internal notes,
 * interviewer feedback scorecards, and internal scheduling history.
 */
public record CandidateInterviewResponse(
        Long id,
        Long applicationId,
        Long jobId,
        String jobTitle,
        String companyName,
        String title,
        InterviewType interviewType,
        Instant scheduledAtUtc,
        String scheduledDisplay,
        String timeZone,
        Integer durationMinutes,
        String meetingLinkOrLocation,
        String candidateInstructions,
        InterviewStatus status,
        List<String> interviewerNames,
        boolean upcoming,
        LocalDateTime updatedAt
) {
    public static CandidateInterviewResponse from(Interview interview) {
        Instant utcInstant = interview.getScheduledAt().toInstant(ZoneOffset.UTC);
        ZoneId zone = StaffInterviewResponse.safeZone(interview.getTimeZone());
        ZonedDateTime zoned = utcInstant.atZone(zone);
        boolean isUpcoming = utcInstant.isAfter(Instant.now())
                && (interview.getStatus() == InterviewStatus.SCHEDULED
                || interview.getStatus() == InterviewStatus.RESCHEDULED);

        return new CandidateInterviewResponse(
                interview.getId(),
                interview.getApplication().getId(),
                interview.getApplication().getJob().getId(),
                interview.getApplication().getJob().getTitle(),
                interview.getApplication().getJob().getCompany().getName(),
                interview.getTitle(),
                interview.getInterviewType(),
                utcInstant,
                StaffInterviewResponse.formatDisplay(zoned),
                zone.getId(),
                interview.getDurationMinutes(),
                interview.getMeetingLinkOrLocation(),
                interview.getCandidateInstructions(),
                interview.getStatus(),
                interview.getInterviewers().stream().map(ii -> ii.getUser().getFullName()).toList(),
                isUpcoming,
                interview.getUpdatedAt()
        );
    }
}
