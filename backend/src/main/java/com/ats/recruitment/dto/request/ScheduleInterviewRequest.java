package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.InterviewRoundType;
import com.ats.recruitment.entity.InterviewType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Payload for scheduling an interview round for a managed job application.
 */
public record ScheduleInterviewRequest(
        @NotNull(message = "Application ID is required")
        Long applicationId,

        @NotBlank(message = "Interview title is required")
        @Size(min = 3, max = 160, message = "Title must be between 3 and 160 characters")
        String title,

        @NotNull(message = "Interview type is required")
        InterviewType interviewType,

        InterviewRoundType roundType,

        @NotBlank(message = "Scheduled date and time is required")
        String scheduledAtLocal,

        @NotBlank(message = "Time zone is required")
        @Size(max = 64, message = "Time zone identifier is too long")
        String timeZone,

        @NotNull(message = "Duration is required")
        @Min(value = 15, message = "Duration must be at least 15 minutes")
        @Max(value = 480, message = "Duration must not exceed 480 minutes")
        Integer durationMinutes,

        @Size(max = 500, message = "Meeting link or location must not exceed 500 characters")
        String meetingLinkOrLocation,

        @Size(max = 3000, message = "Candidate instructions must not exceed 3000 characters")
        String candidateInstructions,

        @Size(max = 3000, message = "Internal notes must not exceed 3000 characters")
        String internalNotes,

        @NotEmpty(message = "Assign at least one interviewer")
        List<Long> interviewerUserIds
) {
}
