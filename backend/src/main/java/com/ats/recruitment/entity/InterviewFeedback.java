package com.ats.recruitment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/**
 * Private structured interviewer scorecard and recommendation, mapped to {@code interview_feedback}.
 */
@Entity
@Table(
        name = "interview_feedback",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_feedback_interview_user",
                columnNames = {"interview_id", "interviewer_user_id"}
        )
)
public class InterviewFeedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interviewer_user_id", nullable = false)
    private User interviewerUser;

    @Column(name = "overall_rating", nullable = false)
    private Integer overallRating;

    @Column(name = "technical_rating")
    private Integer technicalRating;

    @Column(name = "communication_rating")
    private Integer communicationRating;

    @Column(name = "problem_solving_rating")
    private Integer problemSolvingRating;

    @Column(name = "job_knowledge_rating")
    private Integer jobKnowledgeRating;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "ENUM('STRONG_HIRE', 'HIRE', 'SELECT', 'HOLD', 'REJECT', 'NO_HIRE')")
    private InterviewRecommendation recommendation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false,
            columnDefinition = "ENUM('DRAFT', 'SUBMITTED')")
    private FeedbackStatus status = FeedbackStatus.SUBMITTED;

    @Column(columnDefinition = "TEXT")
    private String strengths;

    @Column(columnDefinition = "TEXT")
    private String concerns;

    @Column(name = "summary_comments", columnDefinition = "TEXT")
    private String summaryComments;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private LocalDateTime submittedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.submittedAt == null) {
            this.submittedAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Interview getInterview() {
        return interview;
    }

    public void setInterview(Interview interview) {
        this.interview = interview;
    }

    public User getInterviewerUser() {
        return interviewerUser;
    }

    public void setInterviewerUser(User interviewerUser) {
        this.interviewerUser = interviewerUser;
    }

    public Integer getOverallRating() {
        return overallRating;
    }

    public void setOverallRating(Integer overallRating) {
        this.overallRating = overallRating;
    }

    public Integer getTechnicalRating() {
        return technicalRating;
    }

    public void setTechnicalRating(Integer technicalRating) {
        this.technicalRating = technicalRating;
    }

    public Integer getCommunicationRating() {
        return communicationRating;
    }

    public void setCommunicationRating(Integer communicationRating) {
        this.communicationRating = communicationRating;
    }

    public Integer getProblemSolvingRating() {
        return problemSolvingRating;
    }

    public void setProblemSolvingRating(Integer problemSolvingRating) {
        this.problemSolvingRating = problemSolvingRating;
    }

    public Integer getJobKnowledgeRating() {
        return jobKnowledgeRating;
    }

    public void setJobKnowledgeRating(Integer jobKnowledgeRating) {
        this.jobKnowledgeRating = jobKnowledgeRating;
    }

    public FeedbackStatus getStatus() {
        return status;
    }

    public void setStatus(FeedbackStatus status) {
        this.status = status;
    }

    public InterviewRecommendation getRecommendation() {
        return recommendation;
    }

    public void setRecommendation(InterviewRecommendation recommendation) {
        this.recommendation = recommendation;
    }

    public String getStrengths() {
        return strengths;
    }

    public void setStrengths(String strengths) {
        this.strengths = strengths;
    }

    public String getConcerns() {
        return concerns;
    }

    public void setConcerns(String concerns) {
        this.concerns = concerns;
    }

    public String getSummaryComments() {
        return summaryComments;
    }

    public void setSummaryComments(String summaryComments) {
        this.summaryComments = summaryComments;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
