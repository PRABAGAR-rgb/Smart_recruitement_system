package com.ats.recruitment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Timestamped change log for interview scheduling, rescheduling, completion, and cancellation.
 */
@Entity
@Table(name = "interview_history")
public class InterviewHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    @Column(nullable = false, length = 30)
    private String action;

    @Column(name = "previous_scheduled_at")
    private LocalDateTime previousScheduledAt;

    @Column(name = "new_scheduled_at")
    private LocalDateTime newScheduledAt;

    @Column(name = "previous_time_zone", length = 64)
    private String previousTimeZone;

    @Column(name = "new_time_zone", length = 64)
    private String newTimeZone;

    @Column(length = 500)
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by_user_id", nullable = false)
    private User changedByUser;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private LocalDateTime changedAt;

    @PrePersist
    protected void onCreate() {
        if (this.changedAt == null) {
            this.changedAt = LocalDateTime.now();
        }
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

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public LocalDateTime getPreviousScheduledAt() {
        return previousScheduledAt;
    }

    public void setPreviousScheduledAt(LocalDateTime previousScheduledAt) {
        this.previousScheduledAt = previousScheduledAt;
    }

    public LocalDateTime getNewScheduledAt() {
        return newScheduledAt;
    }

    public void setNewScheduledAt(LocalDateTime newScheduledAt) {
        this.newScheduledAt = newScheduledAt;
    }

    public String getPreviousTimeZone() {
        return previousTimeZone;
    }

    public void setPreviousTimeZone(String previousTimeZone) {
        this.previousTimeZone = previousTimeZone;
    }

    public String getNewTimeZone() {
        return newTimeZone;
    }

    public void setNewTimeZone(String newTimeZone) {
        this.newTimeZone = newTimeZone;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public User getChangedByUser() {
        return changedByUser;
    }

    public void setChangedByUser(User changedByUser) {
        this.changedByUser = changedByUser;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }
}
