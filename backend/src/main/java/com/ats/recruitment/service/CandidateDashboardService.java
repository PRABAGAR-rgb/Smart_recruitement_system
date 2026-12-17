package com.ats.recruitment.service;

import com.ats.recruitment.dto.response.CandidateApplicationResponse;
import com.ats.recruitment.dto.response.CandidateDashboardResponse;
import com.ats.recruitment.dto.response.CandidateDashboardResponse.PendingActionItem;
import com.ats.recruitment.dto.response.CandidateInterviewResponse;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.Resume;
import com.ats.recruitment.repository.CandidateSkillRepository;
import com.ats.recruitment.repository.NotificationRepository;
import com.ats.recruitment.repository.ResumeRepository;
import com.ats.recruitment.repository.SavedJobRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Aggregates live overview metrics, upcoming interviews, and pending actions
 * exclusively for the signed-in candidate.
 */
@Service
public class CandidateDashboardService {

    private final ApplicationService applicationService;
    private final InterviewService interviewService;
    private final ResumeService resumeService;
    private final ResumeRepository resumeRepository;
    private final SavedJobRepository savedJobRepository;
    private final NotificationRepository notificationRepository;
    private final CandidateSkillRepository candidateSkillRepository;

    public CandidateDashboardService(
            ApplicationService applicationService,
            InterviewService interviewService,
            ResumeService resumeService,
            ResumeRepository resumeRepository,
            SavedJobRepository savedJobRepository,
            NotificationRepository notificationRepository,
            CandidateSkillRepository candidateSkillRepository
    ) {
        this.applicationService = applicationService;
        this.interviewService = interviewService;
        this.resumeService = resumeService;
        this.resumeRepository = resumeRepository;
        this.savedJobRepository = savedJobRepository;
        this.notificationRepository = notificationRepository;
        this.candidateSkillRepository = candidateSkillRepository;
    }

    @Transactional
    public CandidateDashboardResponse getDashboard(Long userId) {
        Candidate candidate = resumeService.findOrCreateCandidate(userId);
        List<CandidateApplicationResponse> allApplications = applicationService.listCandidateApplications(userId);
        List<CandidateInterviewResponse> allInterviews = interviewService.listCandidateInterviews(userId);
        List<Resume> resumes = resumeRepository.findAllByCandidateIdOrderByUploadedAtDesc(candidate.getId());

        long activeApplications = allApplications.stream()
                .filter(app -> {
                    String status = app.status() != null ? app.status().trim().toUpperCase(Locale.ROOT) : "";
                    return !"WITHDRAWN".equals(status) && !"REJECTED".equals(status);
                })
                .count();

        List<CandidateInterviewResponse> upcomingInterviews = allInterviews.stream()
                .filter(interview -> interview != null && interview.upcoming())
                .toList();

        long savedJobsCount = savedJobRepository.countByCandidateId(candidate.getId());
        long unreadNotificationsCount = notificationRepository.countByUserIdAndReadFalse(userId);
        boolean hasPrimaryResume = resumes.stream()
                .anyMatch(resume -> resume != null && resume.isPrimary());

        long skillsCount = candidateSkillRepository.findAllByCandidateIdOrderBySkillNameAsc(candidate.getId()).size();
        boolean profileComplete = isNotBlank(candidate.getPhone())
                && isNotBlank(candidate.getLocation())
                && skillsCount > 0
                && (isNotBlank(candidate.getEducation()) || isNotBlank(candidate.getSummary()));

        List<PendingActionItem> pendingActions = new ArrayList<>();
        if (resumes.isEmpty()) {
            pendingActions.add(new PendingActionItem(
                    "UPLOAD_RESUME",
                    "Upload your primary PDF resume",
                    "A valid PDF resume is required before submitting job applications.",
                    "Go to My Resumes",
                    "/candidate/resumes",
                    "HIGH"
            ));
        } else if (!hasPrimaryResume) {
            pendingActions.add(new PendingActionItem(
                    "SET_PRIMARY_RESUME",
                    "Select a primary resume",
                    "Set one of your uploaded PDFs as primary for faster one-click applications.",
                    "Manage Resumes",
                    "/candidate/resumes",
                    "MEDIUM"
            ));
        }

        if (!upcomingInterviews.isEmpty()) {
            CandidateInterviewResponse nextInterview = upcomingInterviews.get(0);
            pendingActions.add(new PendingActionItem(
                    "UPCOMING_INTERVIEW",
                    "Prepare for " + nextInterview.title() + " (" + nextInterview.jobTitle() + ")",
                    "Scheduled on " + nextInterview.scheduledDisplay() + ". Review instructions and meeting details.",
                    "View Schedule",
                    "/candidate/interviews",
                    "HIGH"
            ));
        }

        if (!profileComplete) {
            pendingActions.add(new PendingActionItem(
                    "COMPLETE_PROFILE",
                    "Complete your candidate profile",
                    "Add your phone, location, skills, and education so hiring teams see a complete profile.",
                    "Update Profile",
                    "/candidate/profile",
                    "MEDIUM"
            ));
        }

        if (unreadNotificationsCount > 0) {
            pendingActions.add(new PendingActionItem(
                    "UNREAD_NOTIFICATIONS",
                    unreadNotificationsCount + " unread notification" + (unreadNotificationsCount == 1 ? "" : "s"),
                    "Check recent application status updates or interview invitations.",
                    "View Notifications",
                    "/notifications",
                    "LOW"
            ));
        }

        return new CandidateDashboardResponse(
                allApplications.size(),
                activeApplications,
                upcomingInterviews.size(),
                savedJobsCount,
                unreadNotificationsCount,
                resumes.size(),
                hasPrimaryResume,
                profileComplete,
                pendingActions,
                allApplications.stream().limit(5).toList(),
                upcomingInterviews.stream().limit(5).toList()
        );
    }

    private static boolean isNotBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
