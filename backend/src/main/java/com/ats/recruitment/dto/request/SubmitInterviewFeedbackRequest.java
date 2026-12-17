package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.InterviewRecommendation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Structured post-interview evaluation submitted or saved as draft by an assigned interviewer.
 */
public record SubmitInterviewFeedbackRequest(
        @Min(value = 1, message = "Rating must be between 1 and 5")
        @Max(value = 5, message = "Rating must be between 1 and 5")
        Integer overallRating,

        @Min(value = 1, message = "Technical rating must be between 1 and 5")
        @Max(value = 5, message = "Technical rating must be between 1 and 5")
        Integer technicalRating,

        @Min(value = 1, message = "Communication rating must be between 1 and 5")
        @Max(value = 5, message = "Communication rating must be between 1 and 5")
        Integer communicationRating,

        @Min(value = 1, message = "Problem solving rating must be between 1 and 5")
        @Max(value = 5, message = "Problem solving rating must be between 1 and 5")
        Integer problemSolvingRating,

        @Min(value = 1, message = "Job knowledge rating must be between 1 and 5")
        @Max(value = 5, message = "Job knowledge rating must be between 1 and 5")
        Integer jobKnowledgeRating,

        InterviewRecommendation recommendation,

        @Size(max = 3000, message = "Strengths must not exceed 3000 characters")
        String strengths,

        @Size(max = 3000, message = "Concerns must not exceed 3000 characters")
        String concerns,

        @Size(max = 4000, message = "Summary comments must not exceed 4000 characters")
        String summaryComments,

        Boolean draft
) {
}
