package com.ats.recruitment.entity;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Scheduled interview round linked to an {@link Application}, mapped to {@code interviews}.
 * {@code scheduledAt} is stored in UTC alongside the IANA {@code timeZone} identifier.
 */
@Entity
@Table(name = "interviews")
public class Interview extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private Application application;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scheduled_by_recruiter_id")
    private Recruiter scheduledByRecruiter;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "scheduled_by_user_id", nullable = false)
    private User scheduledByUser;

    @Column(nullable = false, length = 160)
    private String title = "Interview Round";

    @Enumerated(EnumType.STRING)
    @Column(name = "interview_type", nullable = false,
            columnDefinition = "ENUM('ONLINE', 'ONSITE', 'PHONE')")
    private InterviewType interviewType = InterviewType.ONLINE;

    @Enumerated(EnumType.STRING)
    @Column(name = "round_type", length = 40)
    private InterviewRoundType roundType = InterviewRoundType.TECHNICAL;

    @Column(name = "scheduled_at", nullable = false)
    private LocalDateTime scheduledAt;

    @Column(name = "time_zone", nullable = false, length = 64)
    private String timeZone = "UTC";

    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes = 45;

    @Column(name = "meeting_link_or_location", length = 500)
    private String meetingLinkOrLocation;

    @Column(name = "candidate_instructions", columnDefinition = "TEXT")
    private String candidateInstructions;

    @Column(name = "internal_notes", columnDefinition = "TEXT")
    private String internalNotes;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false,
            columnDefinition = "ENUM('SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED', 'RESCHEDULED')")
    private InterviewStatus status = InterviewStatus.SCHEDULED;

    @OneToMany(mappedBy = "interview", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InterviewInterviewer> interviewers = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public Application getApplication() {
        return application;
    }

    public void setApplication(Application application) {
        this.application = application;
    }

    public Recruiter getScheduledByRecruiter() {
        return scheduledByRecruiter;
    }

    public void setScheduledByRecruiter(Recruiter scheduledByRecruiter) {
        this.scheduledByRecruiter = scheduledByRecruiter;
    }

    public User getScheduledByUser() {
        return scheduledByUser;
    }

    public void setScheduledByUser(User scheduledByUser) {
        this.scheduledByUser = scheduledByUser;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public InterviewType getInterviewType() {
        return interviewType;
    }

    public void setInterviewType(InterviewType interviewType) {
        this.interviewType = interviewType;
    }

    public InterviewRoundType getRoundType() {
        return roundType;
    }

    public void setRoundType(InterviewRoundType roundType) {
        this.roundType = roundType;
    }

    public LocalDateTime getScheduledAt() {
        return scheduledAt;
    }

    public void setScheduledAt(LocalDateTime scheduledAt) {
        this.scheduledAt = scheduledAt;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public String getMeetingLinkOrLocation() {
        return meetingLinkOrLocation;
    }

    public void setMeetingLinkOrLocation(String meetingLinkOrLocation) {
        this.meetingLinkOrLocation = meetingLinkOrLocation;
    }

    public String getCandidateInstructions() {
        return candidateInstructions;
    }

    public void setCandidateInstructions(String candidateInstructions) {
        this.candidateInstructions = candidateInstructions;
    }

    public String getInternalNotes() {
        return internalNotes;
    }

    public void setInternalNotes(String internalNotes) {
        this.internalNotes = internalNotes;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    public InterviewStatus getStatus() {
        return status;
    }

    public void setStatus(InterviewStatus status) {
        this.status = status;
    }

    public List<InterviewInterviewer> getInterviewers() {
        return interviewers;
    }

    public void replaceInterviewers(List<User> users) {
        java.util.Set<Long> targetUserIds = users.stream()
                .map(User::getId)
                .collect(java.util.stream.Collectors.toSet());
        this.interviewers.removeIf(link -> link.getUser() == null || !targetUserIds.contains(link.getUser().getId()));
        java.util.Set<Long> existingUserIds = this.interviewers.stream()
                .map(link -> link.getUser().getId())
                .collect(java.util.stream.Collectors.toSet());
        for (User user : users) {
            if (!existingUserIds.contains(user.getId())) {
                InterviewInterviewer link = new InterviewInterviewer();
                link.setInterview(this);
                link.setUser(user);
                this.interviewers.add(link);
                existingUserIds.add(user.getId());
            }
        }
    }
}
