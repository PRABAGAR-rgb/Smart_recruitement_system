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
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Audit record for formal recruiter/admin hiring decisions on an application.
 */
@Entity
@Table(name = "hiring_decisions")
public class HiringDecision extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private Application application;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision_type", nullable = false,
            columnDefinition = "ENUM('HIRE', 'REJECT', 'KEEP_IN_STAGE')")
    private DecisionType decisionType;

    @Column(name = "previous_stage", nullable = false, length = 40)
    private String previousStage;

    @Column(name = "resulting_stage", nullable = false, length = 40)
    private String resultingStage;

    @Column(name = "internal_reason", columnDefinition = "TEXT")
    private String internalReason;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "decided_by_user_id", nullable = false)
    private User decidedByUser;

    @Column(name = "decided_at", nullable = false, updatable = false)
    private LocalDateTime decidedAt;

    @Override
    @PrePersist
    protected void onCreate() {
        super.onCreate();
        if (this.decidedAt == null) {
            this.decidedAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Application getApplication() {
        return application;
    }

    public void setApplication(Application application) {
        this.application = application;
    }

    public DecisionType getDecisionType() {
        return decisionType;
    }

    public void setDecisionType(DecisionType decisionType) {
        this.decisionType = decisionType;
    }

    public String getPreviousStage() {
        return previousStage;
    }

    public void setPreviousStage(String previousStage) {
        this.previousStage = previousStage;
    }

    public String getResultingStage() {
        return resultingStage;
    }

    public void setResultingStage(String resultingStage) {
        this.resultingStage = resultingStage;
    }

    public String getInternalReason() {
        return internalReason;
    }

    public void setInternalReason(String internalReason) {
        this.internalReason = internalReason;
    }

    public User getDecidedByUser() {
        return decidedByUser;
    }

    public void setDecidedByUser(User decidedByUser) {
        this.decidedByUser = decidedByUser;
    }

    public LocalDateTime getDecidedAt() {
        return decidedAt;
    }

    public void setDecidedAt(LocalDateTime decidedAt) {
        this.decidedAt = decidedAt;
    }
}
