package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.ApplicationNote;
import com.ats.recruitment.entity.ApplicationStatusHistory;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.CandidateSkill;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * Recruiter/Admin application review DTO including candidate details, match insights,
 * status history, and private notes.
 */
public record RecruiterApplicationResponse(
        Long id,
        Long jobId,
        String jobTitle,
        String status,
        String coverLetter,
        LocalDateTime appliedAt,
        LocalDateTime updatedAt,
        CandidateOverview candidate,
        ResumeResponse resume,
        MatchInsight matchInsight,
        List<HistoryItem> statusHistory,
        List<NoteItem> internalNotes,
        String emailNotificationStatus,
        String emailNotificationMessage,
        EmailDiagnostics emailDiagnostics
) {
    public record EmailDiagnostics(
            String state,
            String recipient,
            String providerHost,
            String messageId,
            String smtpResponse,
            String diagnosticCode,
            LocalDateTime lastEventAt
    ) {
    }
    public record CandidateOverview(
            Long userId,
            Long candidateId,
            String fullName,
            String email,
            String phone,
            String location,
            String headline,
            Integer yearsOfExperience,
            String education,
            String certifications,
            List<String> skills,
            String linkedinUrl,
            String portfolioUrl
    ) {
        public static CandidateOverview from(Candidate candidate, List<CandidateSkill> candidateSkills) {
            List<String> skillNames = candidateSkills.stream()
                    .map(cs -> cs.getSkill().getName())
                    .toList();
            return new CandidateOverview(
                    candidate.getUser().getId(),
                    candidate.getId(),
                    candidate.getUser().getFullName(),
                    candidate.getUser().getEmail(),
                    candidate.getPhone(),
                    candidate.getLocation(),
                    candidate.getHeadline(),
                    candidate.getYearsOfExperience(),
                    candidate.getEducation(),
                    candidate.getCertifications(),
                    skillNames,
                    candidate.getLinkedinUrl(),
                    candidate.getPortfolioUrl()
            );
        }
    }

    public record MatchInsight(
            BigDecimal matchPercentage,
            List<String> matchedSkills,
            List<String> missingSkills,
            String explanation,
            String advisoryNote
    ) {
        public static MatchInsight from(Application application) {
            return new MatchInsight(
                    application.getMatchPercentage() != null ? application.getMatchPercentage() : BigDecimal.ZERO,
                    splitCsv(application.getMatchingSkillsSnapshot()),
                    splitCsv(application.getMissingSkillsSnapshot()),
                    application.getMatchExplanation(),
                    "Decision support only — final evaluation is made by the hiring team."
            );
        }

        private static List<String> splitCsv(String raw) {
            if (raw == null || raw.isBlank()) {
                return List.of();
            }
            return Arrays.stream(raw.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
        }
    }

    public record HistoryItem(
            Long id,
            String fromStatus,
            String toStatus,
            String changedByName,
            String internalComment,
            LocalDateTime changedAt
    ) {
        public static HistoryItem from(ApplicationStatusHistory history) {
            return new HistoryItem(
                    history.getId(),
                    history.getFromStatus(),
                    history.getToStatus(),
                    history.getChangedByUser().getFullName(),
                    history.getInternalComment(),
                    history.getChangedAt()
            );
        }
    }

    public record NoteItem(
            Long id,
            String authorName,
            String authorEmail,
            String content,
            LocalDateTime createdAt
    ) {
        public static NoteItem from(ApplicationNote note) {
            return new NoteItem(
                    note.getId(),
                    note.getAuthorUser().getFullName(),
                    note.getAuthorUser().getEmail(),
                    note.getContent(),
                    note.getCreatedAt()
            );
        }
    }

    public static RecruiterApplicationResponse from(
            Application application,
            List<CandidateSkill> candidateSkills,
            List<ApplicationStatusHistory> history,
            List<ApplicationNote> notes
    ) {
        return from(application, candidateSkills, history, notes, null, null, null);
    }

    public static RecruiterApplicationResponse from(
            Application application,
            List<CandidateSkill> candidateSkills,
            List<ApplicationStatusHistory> history,
            List<ApplicationNote> notes,
            String emailNotificationStatus,
            String emailNotificationMessage
    ) {
        return from(application, candidateSkills, history, notes, emailNotificationStatus, emailNotificationMessage, null);
    }

    public static RecruiterApplicationResponse from(
            Application application,
            List<CandidateSkill> candidateSkills,
            List<ApplicationStatusHistory> history,
            List<ApplicationNote> notes,
            String emailNotificationStatus,
            String emailNotificationMessage,
            EmailDiagnostics emailDiagnostics
    ) {
        return new RecruiterApplicationResponse(
                application.getId(),
                application.getJob().getId(),
                application.getJob().getTitle(),
                application.getStatus(),
                application.getCoverLetter(),
                application.getAppliedAt(),
                application.getUpdatedAt(),
                CandidateOverview.from(application.getCandidate(), candidateSkills),
                application.getResume() != null ? ResumeResponse.from(application.getResume()) : null,
                MatchInsight.from(application),
                history.stream().map(HistoryItem::from).toList(),
                notes.stream().map(NoteItem::from).toList(),
                emailNotificationStatus,
                emailNotificationMessage,
                emailDiagnostics
        );
    }
}
