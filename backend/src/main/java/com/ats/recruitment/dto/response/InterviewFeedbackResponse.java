package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.FeedbackStatus;
import com.ats.recruitment.entity.InterviewFeedback;
import com.ats.recruitment.entity.InterviewRecommendation;

import java.time.LocalDateTime;

/**
 * Private structured interview scorecard returned only to authorized recruitment staff.
 */
public record InterviewFeedbackResponse(
        Long id,
        Long interviewId,
        Long interviewerUserId,
        String interviewerName,
        String interviewerEmail,
        Integer overallRating,
        Integer technicalRating,
        Integer communicationRating,
        Integer problemSolvingRating,
        Integer jobKnowledgeRating,
        InterviewRecommendation recommendation,
        FeedbackStatus status,
        String strengths,
        String concerns,
        String summaryComments,
        LocalDateTime submittedAt,
        LocalDateTime updatedAt
) {
    public static InterviewFeedbackResponse from(InterviewFeedback feedback) {
        return new InterviewFeedbackResponse(
                feedback.getId(),
                feedback.getInterview().getId(),
                feedback.getInterviewerUser().getId(),
                feedback.getInterviewerUser().getFullName(),
                feedback.getInterviewerUser().getEmail(),
                feedback.getOverallRating(),
                feedback.getTechnicalRating(),
                feedback.getCommunicationRating(),
                feedback.getProblemSolvingRating(),
                feedback.getJobKnowledgeRating(),
                feedback.getRecommendation(),
                feedback.getStatus() != null ? feedback.getStatus() : FeedbackStatus.SUBMITTED,
                feedback.getStrengths(),
                feedback.getConcerns(),
                feedback.getSummaryComments(),
                feedback.getSubmittedAt(),
                feedback.getUpdatedAt()
        );
    }
}
