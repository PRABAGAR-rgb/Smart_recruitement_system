package com.ats.recruitment.service;

import com.ats.recruitment.dto.request.CancelInterviewRequest;
import com.ats.recruitment.dto.request.RescheduleInterviewRequest;
import com.ats.recruitment.dto.request.ScheduleInterviewRequest;
import com.ats.recruitment.dto.request.SubmitInterviewFeedbackRequest;
import com.ats.recruitment.dto.request.UpdateInterviewStatusRequest;
import com.ats.recruitment.dto.response.CandidateInterviewResponse;
import com.ats.recruitment.dto.response.InterviewerDashboardResponse;
import com.ats.recruitment.dto.response.InterviewerOption;
import com.ats.recruitment.dto.response.StaffInterviewResponse;
import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.ApplicationStatusHistory;
import com.ats.recruitment.entity.FeedbackStatus;
import com.ats.recruitment.entity.Interview;
import com.ats.recruitment.entity.InterviewFeedback;
import com.ats.recruitment.entity.InterviewHistory;
import com.ats.recruitment.entity.InterviewRoundType;
import com.ats.recruitment.entity.InterviewStatus;
import com.ats.recruitment.entity.InterviewType;
import com.ats.recruitment.entity.NotificationType;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ConflictException;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.ApplicationStatusHistoryRepository;
import com.ats.recruitment.repository.CandidateSkillRepository;
import com.ats.recruitment.repository.InterviewFeedbackRepository;
import com.ats.recruitment.repository.InterviewHistoryRepository;
import com.ats.recruitment.repository.InterviewRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Manages interview scheduling, rescheduling, cancellation, time-zone validation,
 * in-app notifications, and private structured interviewer feedback.
 */
@Service
public class InterviewService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(InterviewService.class);

    private static final DateTimeFormatter DISPLAY_FMT =
            DateTimeFormatter.ofPattern("dd-MM-yyyy hh:mm a", Locale.ENGLISH);

    private final InterviewRepository interviewRepository;
    private final InterviewHistoryRepository historyRepository;
    private final InterviewFeedbackRepository feedbackRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository applicationHistoryRepository;
    private final CandidateSkillRepository candidateSkillRepository;
    private final RecruiterRepository recruiterRepository;
    private final UserRepository userRepository;
    private final JobService jobService;
    private final NotificationService notificationService;
    private final SystemSettingsService systemSettingsService;
    private final AuditLogService auditLogService;
    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;

    public InterviewService(
            InterviewRepository interviewRepository,
            InterviewHistoryRepository historyRepository,
            InterviewFeedbackRepository feedbackRepository,
            ApplicationRepository applicationRepository,
            ApplicationStatusHistoryRepository applicationHistoryRepository,
            CandidateSkillRepository candidateSkillRepository,
            RecruiterRepository recruiterRepository,
            UserRepository userRepository,
            JobService jobService,
            NotificationService notificationService,
            SystemSettingsService systemSettingsService,
            AuditLogService auditLogService,
            EmailService emailService,
            EmailTemplateService emailTemplateService
    ) {
        this.interviewRepository = interviewRepository;
        this.historyRepository = historyRepository;
        this.feedbackRepository = feedbackRepository;
        this.applicationRepository = applicationRepository;
        this.applicationHistoryRepository = applicationHistoryRepository;
        this.candidateSkillRepository = candidateSkillRepository;
        this.recruiterRepository = recruiterRepository;
        this.userRepository = userRepository;
        this.jobService = jobService;
        this.notificationService = notificationService;
        this.systemSettingsService = systemSettingsService;
        this.auditLogService = auditLogService;
        this.emailService = emailService;
        this.emailTemplateService = emailTemplateService;
    }

    @Transactional(readOnly = true)
    public List<InterviewerOption> listSelectableInterviewers(AuthenticatedUser currentUser) {
        List<User> staff = userRepository.findAllByRoleInAndActiveTrueOrderByFullNameAsc(
                List.of(Role.INTERVIEWER, Role.RECRUITER, Role.COMPANY_ADMIN, Role.SUPER_ADMIN, Role.ADMIN)
        );
        if (currentUser.getRole().isPlatformAdmin()) {
            return staff.stream().map(InterviewerOption::from).toList();
        }
        Long callerCompanyId = currentUser.getRole() == Role.COMPANY_ADMIN
                ? jobService.requireOwnedCompany(currentUser.getId()).getId()
                : recruiterRepository.findByUserId(currentUser.getId())
                        .map(r -> r.getCompany().getId())
                        .orElse(null);

        return staff.stream()
                .filter(u -> u.getRole() != Role.RECRUITER || isSameCompanyRecruiter(u.getId(), callerCompanyId))
                .map(InterviewerOption::from)
                .toList();
    }

    @Transactional
    public StaffInterviewResponse scheduleInterview(
            ScheduleInterviewRequest request,
            AuthenticatedUser currentUser
    ) {
        Application application = applicationRepository.findWithDetailsById(request.applicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found."));
        jobService.findApplicationAuthorizedJob(application.getJob().getId(), currentUser);

        if ("REJECTED".equalsIgnoreCase(application.getStatus())
                || "WITHDRAWN".equalsIgnoreCase(application.getStatus())) {
            throw new BadRequestException("Cannot schedule an interview for a closed or rejected application.");
        }

        if (!systemSettingsService.getEnabledInterviewTypes().contains(request.interviewType())) {
            throw new BadRequestException(
                    "Interview type " + request.interviewType().name() + " is currently disabled in system settings."
            );
        }

        String normalizedLocation = trimToNull(request.meetingLinkOrLocation());
        if ((request.interviewType() == InterviewType.ONLINE || request.interviewType() == InterviewType.ONSITE)
                && normalizedLocation == null) {
            throw new BadRequestException(
                    request.interviewType() == InterviewType.ONLINE
                            ? "Meeting link is required for online interviews."
                            : "Onsite address or room location is required for onsite interviews."
            );
        }

        ZoneId zoneId = validateTimeZone(request.timeZone());
        Instant scheduledInstant = parseFutureInstant(request.scheduledAtLocal(), zoneId);
        LocalDateTime utcDateTime = LocalDateTime.ofInstant(scheduledInstant, ZoneOffset.UTC);

        if (interviewRepository.existsByApplicationIdAndScheduledAtAndTitleIgnoreCaseAndStatusIn(
                application.getId(),
                utcDateTime,
                request.title().trim(),
                List.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED)
        )) {
            throw new ConflictException(
                    "An interview with this title is already scheduled at the selected date and time."
            );
        }

        User actor = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        Recruiter schedulerRecruiter = recruiterRepository.findByUserId(currentUser.getId())
                .orElse(application.getJob().getRecruiter());

        List<User> interviewers = resolveValidInterviewers(
                request.interviewerUserIds(),
                application.getJob().getCompany().getId(),
                currentUser.getRole()
        );

        Interview interview = new Interview();
        interview.setApplication(application);
        interview.setScheduledByRecruiter(schedulerRecruiter);
        interview.setScheduledByUser(actor);
        interview.setTitle(request.title().trim());
        interview.setInterviewType(request.interviewType());
        interview.setRoundType(request.roundType() != null ? request.roundType() : InterviewRoundType.TECHNICAL);
        interview.setScheduledAt(utcDateTime);
        interview.setTimeZone(zoneId.getId());
        interview.setDurationMinutes(request.durationMinutes());
        interview.setMeetingLinkOrLocation(trimToNull(request.meetingLinkOrLocation()));
        interview.setCandidateInstructions(trimToNull(request.candidateInstructions()));
        interview.setInternalNotes(trimToNull(request.internalNotes()));
        interview.setStatus(InterviewStatus.SCHEDULED);
        interview.replaceInterviewers(interviewers);

        Interview saved = interviewRepository.save(interview);

        recordInterviewHistory(saved, "SCHEDULED", null, utcDateTime, null, zoneId.getId(), null, actor);
        advanceApplicationToInterviewIfEarly(application, actor);

        String formattedWhen = formatInstantInZone(scheduledInstant, zoneId);
        notifyCandidate(
                saved,
                NotificationType.INTERVIEW_SCHEDULED,
                "Interview scheduled: " + saved.getTitle() + " — " + application.getJob().getTitle(),
                buildCandidateMessage("scheduled", saved, formattedWhen)
        );
        for (User interviewer : interviewers) {
            notifyInterviewer(
                    saved,
                    interviewer,
                    NotificationType.INTERVIEW_SCHEDULED,
                    "Assigned interview: " + saved.getTitle(),
                    buildInterviewerMessage("scheduled", saved, formattedWhen)
            );
        }

        return toStaffResponse(saved);
    }

    @Transactional
    public StaffInterviewResponse rescheduleInterview(
            Long interviewId,
            RescheduleInterviewRequest request,
            AuthenticatedUser currentUser
    ) {
        Interview interview = interviewRepository.findWithDetailsById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found."));
        ensureRecruiterCanManageInterview(interview, currentUser);

        if (interview.getStatus() == InterviewStatus.CANCELLED
                || interview.getStatus() == InterviewStatus.COMPLETED) {
            throw new BadRequestException("Cannot reschedule a completed or cancelled interview.");
        }

        InterviewType effectiveType = request.interviewType() != null
                ? request.interviewType()
                : interview.getInterviewType();
        String effectiveLocation = request.meetingLinkOrLocation() != null
                ? trimToNull(request.meetingLinkOrLocation())
                : trimToNull(interview.getMeetingLinkOrLocation());
        if ((effectiveType == InterviewType.ONLINE || effectiveType == InterviewType.ONSITE)
                && effectiveLocation == null) {
            throw new BadRequestException(
                    effectiveType == InterviewType.ONLINE
                            ? "Meeting link is required for online interviews."
                            : "Onsite address or room location is required for onsite interviews."
            );
        }

        ZoneId zoneId = validateTimeZone(request.timeZone());
        Instant newInstant = parseFutureInstant(request.scheduledAtLocal(), zoneId);
        LocalDateTime newUtc = LocalDateTime.ofInstant(newInstant, ZoneOffset.UTC);

        User actor = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        LocalDateTime previousUtc = interview.getScheduledAt();
        String previousZone = interview.getTimeZone();
        Set<Long> previousInterviewerIds = new LinkedHashSet<>(
                interview.getInterviewers().stream().map(ii -> ii.getUser().getId()).toList()
        );
        List<User> previousInterviewers = interview.getInterviewers().stream()
                .map(ii -> ii.getUser())
                .toList();

        if (request.title() != null && !request.title().isBlank()) {
            interview.setTitle(request.title().trim());
        }
        if (request.interviewType() != null) {
            if (!systemSettingsService.getEnabledInterviewTypes().contains(request.interviewType())) {
                throw new BadRequestException(
                        "Interview type " + request.interviewType().name() + " is currently disabled in system settings."
                );
            }
            interview.setInterviewType(request.interviewType());
        }
        if (request.roundType() != null) {
            interview.setRoundType(request.roundType());
        }
        interview.setScheduledAt(newUtc);
        interview.setTimeZone(zoneId.getId());
        interview.setDurationMinutes(request.durationMinutes());
        if (request.meetingLinkOrLocation() != null) {
            interview.setMeetingLinkOrLocation(trimToNull(request.meetingLinkOrLocation()));
        }
        if (request.candidateInstructions() != null) {
            interview.setCandidateInstructions(trimToNull(request.candidateInstructions()));
        }
        if (request.internalNotes() != null) {
            interview.setInternalNotes(trimToNull(request.internalNotes()));
        }
        interview.setStatus(InterviewStatus.RESCHEDULED);

        List<User> updatedInterviewers = previousInterviewers;
        if (request.interviewerUserIds() != null && !request.interviewerUserIds().isEmpty()) {
            updatedInterviewers = resolveValidInterviewers(
                    request.interviewerUserIds(),
                    interview.getApplication().getJob().getCompany().getId(),
                    currentUser.getRole()
            );
            interview.replaceInterviewers(updatedInterviewers);
        }

        Interview saved = interviewRepository.save(interview);
        recordInterviewHistory(
                saved,
                "RESCHEDULED",
                previousUtc,
                newUtc,
                previousZone,
                zoneId.getId(),
                trimToNull(request.reason()),
                actor
        );

        String formattedWhen = formatInstantInZone(newInstant, zoneId);
        notifyCandidate(
                saved,
                NotificationType.INTERVIEW_UPDATED,
                "Interview rescheduled: " + saved.getTitle() + " — " + saved.getApplication().getJob().getTitle(),
                buildCandidateMessage("rescheduled", saved, formattedWhen)
        );

        Set<Long> updatedIds = new LinkedHashSet<>(updatedInterviewers.stream().map(interviewer -> interviewer.getId()).toList());
        for (User interviewer : updatedInterviewers) {
            boolean newlyAdded = !previousInterviewerIds.contains(interviewer.getId());
            notifyInterviewer(
                    saved,
                    interviewer,
                    newlyAdded ? NotificationType.INTERVIEW_SCHEDULED : NotificationType.INTERVIEW_UPDATED,
                    (newlyAdded ? "Assigned interview: " : "Interview rescheduled: ") + saved.getTitle(),
                    buildInterviewerMessage(newlyAdded ? "scheduled" : "rescheduled", saved, formattedWhen)
            );
        }
        for (User oldInterviewer : previousInterviewers) {
            if (!updatedIds.contains(oldInterviewer.getId())) {
                notifyInterviewer(
                        saved,
                        oldInterviewer,
                        NotificationType.INTERVIEW_CANCELLED,
                        "Removed from interview: " + saved.getTitle(),
                        "You are no longer assigned to " + saved.getTitle()
                                + " for " + saved.getApplication().getCandidate().getUser().getFullName() + "."
                );
            }
        }

        return toStaffResponse(saved);
    }

    @Transactional
    public StaffInterviewResponse cancelInterview(
            Long interviewId,
            CancelInterviewRequest request,
            AuthenticatedUser currentUser
    ) {
        Interview interview = interviewRepository.findWithDetailsById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found."));
        ensureRecruiterCanManageInterview(interview, currentUser);

        if (interview.getStatus() == InterviewStatus.CANCELLED) {
            throw new BadRequestException("Interview is already cancelled.");
        }
        if (interview.getStatus() == InterviewStatus.COMPLETED) {
            throw new BadRequestException("Completed interviews cannot be cancelled.");
        }

        User actor = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        String reason = request != null ? trimToNull(request.reason()) : null;
        interview.setStatus(InterviewStatus.CANCELLED);
        interview.setCancellationReason(reason);
        Interview saved = interviewRepository.save(interview);

        recordInterviewHistory(
                saved,
                "CANCELLED",
                saved.getScheduledAt(),
                null,
                saved.getTimeZone(),
                null,
                reason,
                actor
        );

        String formattedWhen = formatInstantInZone(
                saved.getScheduledAt().toInstant(ZoneOffset.UTC),
                StaffInterviewResponse.safeZone(saved.getTimeZone())
        );

        notifyCandidate(
                saved,
                NotificationType.INTERVIEW_CANCELLED,
                "Interview cancelled: " + saved.getTitle() + " — " + saved.getApplication().getJob().getTitle(),
                "Your " + saved.getInterviewType() + " interview (" + saved.getTitle() + ") previously set for "
                        + formattedWhen + " has been cancelled."
        );
        for (var ii : saved.getInterviewers()) {
            notifyInterviewer(
                    saved,
                    ii.getUser(),
                    NotificationType.INTERVIEW_CANCELLED,
                    "Interview cancelled: " + saved.getTitle(),
                    "The " + saved.getInterviewType() + " interview with "
                            + saved.getApplication().getCandidate().getUser().getFullName()
                            + " on " + formattedWhen + " has been cancelled."
            );
        }

        return toStaffResponse(saved);
    }

    @Transactional
    public StaffInterviewResponse completeInterview(Long interviewId, AuthenticatedUser currentUser) {
        Interview interview = interviewRepository.findWithDetailsById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found."));
        jobService.findAuthorizedJob(interview.getApplication().getJob().getId(), currentUser);

        if (interview.getStatus() == InterviewStatus.CANCELLED) {
            throw new BadRequestException("Cancelled interviews cannot be marked completed.");
        }

        User actor = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        interview.setStatus(InterviewStatus.COMPLETED);
        Interview saved = interviewRepository.save(interview);
        recordInterviewHistory(
                saved, "COMPLETED", saved.getScheduledAt(), saved.getScheduledAt(),
                saved.getTimeZone(), saved.getTimeZone(), null, actor
        );
        return toStaffResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<StaffInterviewResponse> listManagedInterviews(AuthenticatedUser currentUser) {
        List<Interview> interviews;
        if (currentUser.getRole().isPlatformAdmin()) {
            interviews = interviewRepository.findAllByOrderByScheduledAtAsc();
        } else if (currentUser.getRole() == Role.COMPANY_ADMIN) {
            Long companyId = jobService.requireOwnedCompany(currentUser.getId()).getId();
            interviews = interviewRepository.findAllByApplicationJobCompanyIdOrderByScheduledAtAsc(companyId);
        } else {
            interviews = interviewRepository.findAllByApplicationJobRecruiterUserIdOrderByScheduledAtAsc(
                    currentUser.getId());
        }
        return interviews.stream().map(i -> toStaffResponse(i, currentUser.getId())).toList();
    }

    @Transactional(readOnly = true)
    public List<StaffInterviewResponse> listApplicationInterviews(
            Long applicationId,
            AuthenticatedUser currentUser
    ) {
        Application application = applicationRepository.findWithDetailsById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found."));
        jobService.findAuthorizedJob(application.getJob().getId(), currentUser);
        return interviewRepository.findAllByApplicationIdOrderByScheduledAtAsc(applicationId).stream()
                .map(i -> toStaffResponse(i, currentUser.getId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CandidateInterviewResponse> listCandidateInterviews(Long candidateUserId) {
        return interviewRepository.findAllByApplicationCandidateUserIdOrderByScheduledAtAsc(candidateUserId).stream()
                .map(CandidateInterviewResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StaffInterviewResponse> listAssignedInterviews(Long interviewerUserId) {
        return listAssignedInterviews(interviewerUserId, null, null, null, null);
    }

    @Transactional(readOnly = true)
    public List<StaffInterviewResponse> listAssignedInterviews(
            Long interviewerUserId,
            String query,
            InterviewStatus statusFilter,
            InterviewType typeFilter,
            String dateIso
    ) {
        String qNorm = trimToNull(query);
        String qLower = qNorm != null ? qNorm.toLowerCase(Locale.ROOT) : null;
        LocalDate targetDate = parseOptionalDate(dateIso);

        return interviewRepository.findDistinctByInterviewersUserIdOrderByScheduledAtAsc(interviewerUserId).stream()
                .filter(i -> statusFilter == null || i.getStatus() == statusFilter)
                .filter(i -> typeFilter == null || i.getInterviewType() == typeFilter)
                .filter(i -> targetDate == null || isInterviewOnDate(i, targetDate))
                .filter(i -> qLower == null || matchesInterviewQuery(i, qLower))
                .map(i -> toStaffResponse(i, interviewerUserId))
                .toList();
    }

    @Transactional(readOnly = true)
    public InterviewerDashboardResponse getInterviewerDashboard(Long interviewerUserId) {
        List<Interview> assigned = interviewRepository.findDistinctByInterviewersUserIdOrderByScheduledAtAsc(interviewerUserId);
        List<StaffInterviewResponse> responses = assigned.stream()
                .map(i -> toStaffResponse(i, interviewerUserId))
                .toList();

        long totalAssigned = responses.size();
        long upcomingCount = responses.stream().filter(response -> response.upcoming()).count();
        long completedCount = responses.stream().filter(r -> r.status() == InterviewStatus.COMPLETED).count();
        long pendingFeedbackCount = responses.stream()
                .filter(r -> r.status() != InterviewStatus.CANCELLED)
                .filter(r -> r.feedbacks().stream().noneMatch(fb ->
                        fb.interviewerUserId().equals(interviewerUserId) && fb.status() == FeedbackStatus.SUBMITTED))
                .count();

        List<StaffInterviewResponse> todaysInterviews = new ArrayList<>();
        for (int idx = 0; idx < assigned.size(); idx++) {
            Interview entity = assigned.get(idx);
            ZoneId zone = StaffInterviewResponse.safeZone(entity.getTimeZone());
            LocalDate localToday = LocalDate.now(zone);
            if (isInterviewOnDate(entity, localToday)) {
                todaysInterviews.add(responses.get(idx));
            }
        }

        List<InterviewerDashboardResponse.RecentActivityItem> activities = new ArrayList<>();
        for (Interview entity : assigned) {
            String candidateName = entity.getApplication().getCandidate().getUser().getFullName();
            String jobTitle = entity.getApplication().getJob().getTitle();
            for (InterviewHistory h : historyRepository.findAllByInterviewIdOrderByChangedAtDesc(entity.getId())) {
                activities.add(new InterviewerDashboardResponse.RecentActivityItem(
                        entity.getId(),
                        entity.getTitle(),
                        candidateName,
                        jobTitle,
                        h.getAction(),
                        h.getReason() != null ? h.getReason() : ("Interview " + h.getAction().toLowerCase(Locale.ROOT)),
                        h.getChangedByUser().getFullName(),
                        h.getChangedAt()
                ));
            }
            for (InterviewFeedback fb : feedbackRepository.findAllByInterviewIdOrderBySubmittedAtDesc(entity.getId())) {
                if (fb.getStatus() == FeedbackStatus.SUBMITTED || fb.getInterviewerUser().getId().equals(interviewerUserId)) {
                    activities.add(new InterviewerDashboardResponse.RecentActivityItem(
                            entity.getId(),
                            entity.getTitle(),
                            candidateName,
                            jobTitle,
                            fb.getStatus() == FeedbackStatus.DRAFT ? "FEEDBACK_DRAFT" : "FEEDBACK_SUBMITTED",
                            fb.getRecommendation() != null
                                    ? "Evaluation (" + fb.getRecommendation().name() + ")"
                                    : "Evaluation saved",
                            fb.getInterviewerUser().getFullName(),
                            fb.getUpdatedAt()
                    ));
                }
            }
        }
        activities.sort((first, second) -> second.occurredAt().compareTo(first.occurredAt()));
        if (activities.size() > 10) {
            activities = activities.subList(0, 10);
        }

        return new InterviewerDashboardResponse(
                totalAssigned,
                upcomingCount,
                completedCount,
                pendingFeedbackCount,
                todaysInterviews,
                activities
        );
    }

    @Transactional(readOnly = true)
    public StaffInterviewResponse getAuthorizedStaffInterview(
            Long interviewId,
            AuthenticatedUser currentUser
    ) {
        Interview interview = findAuthorizedStaffInterviewEntity(interviewId, currentUser);
        return toStaffResponse(interview, currentUser.getId());
    }

    @Transactional
    public StaffInterviewResponse updateAssignedInterviewStatus(
            Long interviewId,
            UpdateInterviewStatusRequest request,
            AuthenticatedUser currentUser
    ) {
        Interview interview = findAuthorizedStaffInterviewEntity(interviewId, currentUser);
        if (interview.getStatus() == InterviewStatus.CANCELLED) {
            throw new BadRequestException("Cannot change status of a cancelled interview.");
        }

        InterviewStatus nextStatus = request.status();
        if (nextStatus != InterviewStatus.IN_PROGRESS && nextStatus != InterviewStatus.COMPLETED) {
            throw new BadRequestException("Only IN_PROGRESS or COMPLETED status updates are allowed here.");
        }
        if (interview.getStatus() == InterviewStatus.COMPLETED && nextStatus == InterviewStatus.IN_PROGRESS) {
            throw new BadRequestException("Completed interviews cannot revert to IN_PROGRESS.");
        }

        User actor = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        interview.setStatus(nextStatus);
        Interview saved = interviewRepository.save(interview);
        recordInterviewHistory(
                saved,
                nextStatus.name(),
                saved.getScheduledAt(),
                saved.getScheduledAt(),
                saved.getTimeZone(),
                saved.getTimeZone(),
                trimToNull(request.note()),
                actor
        );
        return toStaffResponse(saved, currentUser.getId());
    }

    @Transactional
    public StaffInterviewResponse submitFeedback(
            Long interviewId,
            SubmitInterviewFeedbackRequest request,
            AuthenticatedUser currentUser
    ) {
        Interview interview = interviewRepository.findWithDetailsById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found."));

        boolean isAssignedInterviewer = interview.getInterviewers().stream()
                .anyMatch(ii -> ii.getUser().getId().equals(currentUser.getId()));
        if (!isAssignedInterviewer) {
            throw new ForbiddenException("Only interviewers assigned to this interview may submit feedback.");
        }
        if (interview.getStatus() == InterviewStatus.CANCELLED) {
            throw new BadRequestException("Cannot submit feedback for a cancelled interview.");
        }

        InterviewFeedback existing = feedbackRepository
                .findByInterviewIdAndInterviewerUserId(interviewId, currentUser.getId())
                .orElse(null);

        if (existing != null && existing.getStatus() == FeedbackStatus.SUBMITTED) {
            throw new ForbiddenException("Submitted feedback is locked and cannot be modified.");
        }

        boolean isDraft = Boolean.TRUE.equals(request.draft());
        String summaryTrimmed = trimToNull(request.summaryComments());

        if (!isDraft) {
            if (request.overallRating() == null) {
                throw new BadRequestException("Overall rating (1–5) is required when submitting feedback.");
            }
            if (request.recommendation() == null) {
                throw new BadRequestException("Recommendation is required when submitting feedback.");
            }
            if (summaryTrimmed == null || summaryTrimmed.length() < 5) {
                throw new BadRequestException("Interview notes / summary comments must be at least 5 characters.");
            }
        }

        User interviewer = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        InterviewFeedback feedback = existing != null ? existing : new InterviewFeedback();
        if (existing == null) {
            feedback.setInterview(interview);
            feedback.setInterviewerUser(interviewer);
        }

        Integer overallRating = request.overallRating();
        feedback.setOverallRating(overallRating != null ? overallRating : 3);
        feedback.setTechnicalRating(request.technicalRating());
        feedback.setCommunicationRating(request.communicationRating());
        feedback.setProblemSolvingRating(request.problemSolvingRating());
        feedback.setJobKnowledgeRating(request.jobKnowledgeRating());
        feedback.setRecommendation(request.recommendation());
        feedback.setStatus(isDraft ? FeedbackStatus.DRAFT : FeedbackStatus.SUBMITTED);
        feedback.setStrengths(trimToNull(request.strengths()));
        feedback.setConcerns(trimToNull(request.concerns()));
        feedback.setSummaryComments(summaryTrimmed);
        feedbackRepository.save(feedback);

        if (!isDraft) {
            String recLabel = request.recommendation().name();
            auditLogService.record(
                    interviewer,
                    "INTERVIEW_FEEDBACK_SUBMITTED",
                    "INTERVIEW",
                    interview.getId(),
                    "Submitted interview feedback scorecard (" + recLabel
                            + ") for interview #" + interview.getId()
            );

            Set<Long> notifiedUserIds = new LinkedHashSet<>();
            notifiedUserIds.add(interviewer.getId());

            User scheduler = interview.getScheduledByUser();
            if (scheduler != null && notifiedUserIds.add(scheduler.getId())) {
                notificationService.createNotification(
                        scheduler,
                        NotificationType.SYSTEM,
                        "Interview feedback submitted: " + interview.getTitle(),
                        interviewer.getFullName() + " submitted feedback (" + recLabel
                                + ") for " + interview.getApplication().getCandidate().getUser().getFullName()
                                + " (" + interview.getApplication().getJob().getTitle() + ").",
                        "JOB",
                        interview.getApplication().getJob().getId()
                );
            }

            User jobOwner = interview.getApplication().getJob().getRecruiter() != null
                    ? interview.getApplication().getJob().getRecruiter().getUser()
                    : null;
            if (jobOwner != null && notifiedUserIds.add(jobOwner.getId())) {
                notificationService.createNotification(
                        jobOwner,
                        NotificationType.SYSTEM,
                        "Interview feedback submitted: " + interview.getTitle(),
                        interviewer.getFullName() + " submitted feedback (" + recLabel
                                + ") for " + interview.getApplication().getCandidate().getUser().getFullName()
                                + " (" + interview.getApplication().getJob().getTitle() + ").",
                        "JOB",
                        interview.getApplication().getJob().getId()
                );
            }
        }

        return toStaffResponse(interview, currentUser.getId());
    }

    private void ensureRecruiterCanManageInterview(Interview interview, AuthenticatedUser currentUser) {
        boolean isAssignedInterviewer = currentUser.getRole() == Role.RECRUITER
                && interview.getInterviewers().stream()
                        .anyMatch(ii -> ii.getUser().getId().equals(currentUser.getId()));
        if (isAssignedInterviewer) {
            return;
        }
        jobService.findApplicationAuthorizedJob(interview.getApplication().getJob().getId(), currentUser);
    }

    private Interview findAuthorizedStaffInterviewEntity(Long interviewId, AuthenticatedUser currentUser) {
        Interview interview = interviewRepository.findWithDetailsById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found."));
        boolean isPlatformAdmin = currentUser.getRole().isPlatformAdmin();
        boolean isCompanyAdminOwner = currentUser.getRole() == Role.COMPANY_ADMIN
                && interview.getApplication().getJob().getCompany().getId()
                        .equals(jobService.requireOwnedCompany(currentUser.getId()).getId());
        boolean isJobOwner = interview.getApplication().getJob().getRecruiter() != null
                && interview.getApplication().getJob().getRecruiter().getUser().getId().equals(currentUser.getId());
        boolean isAssignedInterviewer = interview.getInterviewers().stream()
                .anyMatch(ii -> ii.getUser().getId().equals(currentUser.getId()));

        if (!isPlatformAdmin && !isCompanyAdminOwner && !isJobOwner && !isAssignedInterviewer) {
            throw new ForbiddenException("You do not have permission to access this interview.");
        }
        return interview;
    }

    private List<User> resolveValidInterviewers(
            List<Long> userIds,
            Long jobCompanyId,
            Role callerRole
    ) {
        Set<Long> uniqueIds = new LinkedHashSet<>(userIds);
        List<User> resolved = new ArrayList<>();
        for (Long id : uniqueIds) {
            User user = userRepository.findById(id)
                    .orElseThrow(() -> new BadRequestException("Selected interviewer account not found (id=" + id + ")."));
            if (!user.isActive() || user.getRole() == Role.CANDIDATE) {
                throw new BadRequestException("Only active staff members can be assigned as interviewers.");
            }
            if ((callerRole == Role.RECRUITER || callerRole == Role.COMPANY_ADMIN)
                    && user.getRole() == Role.RECRUITER
                    && !isSameCompanyRecruiter(user.getId(), jobCompanyId)) {
                throw new ForbiddenException("Cannot assign a recruiter from another company.");
            }
            resolved.add(user);
        }
        return resolved;
    }

    private boolean isSameCompanyRecruiter(Long userId, Long targetCompanyId) {
        if (targetCompanyId == null) return false;
        return recruiterRepository.findByUserId(userId)
                .map(r -> r.getCompany().getId().equals(targetCompanyId))
                .orElse(false);
    }

    private void advanceApplicationToInterviewIfEarly(Application application, User actor) {
        String current = application.getStatus();
        if ("APPLIED".equalsIgnoreCase(current) || "SCREENING".equalsIgnoreCase(current)) {
            application.setStatus("INTERVIEW");
            applicationRepository.save(application);

            ApplicationStatusHistory history = new ApplicationStatusHistory();
            history.setApplication(application);
            history.setFromStatus(current);
            history.setToStatus("INTERVIEW");
            history.setChangedByUser(actor);
            history.setInternalComment("Moved automatically when interview was scheduled.");
            applicationHistoryRepository.save(history);
        }
    }

    private void recordInterviewHistory(
            Interview interview,
            String action,
            LocalDateTime prevAt,
            LocalDateTime newAt,
            String prevZone,
            String newZone,
            String reason,
            User actor
    ) {
        InterviewHistory entry = new InterviewHistory();
        entry.setInterview(interview);
        entry.setAction(action);
        entry.setPreviousScheduledAt(prevAt);
        entry.setNewScheduledAt(newAt);
        entry.setPreviousTimeZone(prevZone);
        entry.setNewTimeZone(newZone);
        entry.setReason(reason);
        entry.setChangedByUser(actor);
        historyRepository.save(entry);

        auditLogService.record(
                actor,
                "INTERVIEW_" + action,
                "INTERVIEW",
                interview.getId(),
                "Interview #" + interview.getId() + " (" + interview.getTitle() + ") " + action.toLowerCase(Locale.ROOT)
        );
    }

    private void notifyCandidate(
            Interview interview,
            NotificationType type,
            String title,
            String message
    ) {
        try {
            notificationService.createNotification(
                    interview.getApplication().getCandidate().getUser(),
                    type,
                    title,
                    message,
                    "INTERVIEW",
                    interview.getId()
            );
            String whenIst = formatInstantInZone(
                    interview.getScheduledAt().toInstant(ZoneOffset.UTC),
                    StaffInterviewResponse.safeZone(interview.getTimeZone())
            );
            emailService.sendEmailAsync(
                    interview.getApplication().getCandidate().getUser().getEmail(),
                    emailTemplateService.interviewUpdate(
                            interview.getApplication().getCandidate().getUser().getFullName(),
                            title,
                            interview.getApplication().getJob().getTitle(),
                            interview.getTitle(),
                            whenIst,
                            interview.getDurationMinutes(),
                            interview.getInterviewType().name(),
                            interview.getMeetingLinkOrLocation(),
                            interview.getCandidateInstructions(),
                            emailService.getFrontendBaseUrl() + "/candidate/interviews"
                    ),
                    "interview-" + type.name() + "-" + interview.getId() + "-" + interview.getScheduledAt()
            );
        } catch (Exception ex) {
            log.warn("Failed to notify candidate for interview {}: {}", interview.getId(), ex.getMessage());
        }
    }

    private void notifyInterviewer(
            Interview interview,
            User interviewer,
            NotificationType type,
            String title,
            String message
    ) {
        try {
            notificationService.createNotification(
                    interviewer,
                    type,
                    title,
                    message,
                    "INTERVIEW",
                    interview.getId()
            );
            String whenIst = formatInstantInZone(
                    interview.getScheduledAt().toInstant(ZoneOffset.UTC),
                    StaffInterviewResponse.safeZone(interview.getTimeZone())
            );
            emailService.sendEmailAsync(
                    interviewer.getEmail(),
                    emailTemplateService.interviewUpdate(
                            interviewer.getFullName(),
                            title,
                            interview.getApplication().getJob().getTitle(),
                            interview.getTitle(),
                            whenIst,
                            interview.getDurationMinutes(),
                            interview.getInterviewType().name(),
                            interview.getMeetingLinkOrLocation(),
                            null,
                            emailService.getFrontendBaseUrl() + "/interviewer/interviews"
                    ),
                    "interview-" + type.name() + "-" + interview.getId() + "-" + interview.getScheduledAt()
            );
        } catch (Exception ex) {
            log.warn("Failed to notify interviewer {} for interview {}: {}",
                    interviewer.getId(), interview.getId(), ex.getMessage());
        }
    }

    private static String buildCandidateMessage(String verb, Interview interview, String formattedWhen) {
        StringBuilder sb = new StringBuilder();
        sb.append("Your ").append(interview.getInterviewType()).append(" interview (")
                .append(interview.getTitle()).append(") for ")
                .append(interview.getApplication().getJob().getTitle())
                .append(" has been ").append(verb).append(" for ")
                .append(formattedWhen)
                .append(" (").append(interview.getDurationMinutes()).append(" mins).");
        if (interview.getMeetingLinkOrLocation() != null) {
            sb.append(" Location/Link: ").append(interview.getMeetingLinkOrLocation()).append(".");
        }
        if (interview.getCandidateInstructions() != null) {
            sb.append(" Instructions: ").append(interview.getCandidateInstructions());
        }
        return sb.toString();
    }

    private static String buildInterviewerMessage(String verb, Interview interview, String formattedWhen) {
        StringBuilder sb = new StringBuilder();
        sb.append(interview.getInterviewType()).append(" interview (")
                .append(interview.getTitle()).append(") with ")
                .append(interview.getApplication().getCandidate().getUser().getFullName())
                .append(" for ").append(interview.getApplication().getJob().getTitle())
                .append(" has been ").append(verb).append(" for ")
                .append(formattedWhen)
                .append(" (").append(interview.getDurationMinutes()).append(" mins).");
        if (interview.getMeetingLinkOrLocation() != null) {
            sb.append(" Location/Link: ").append(interview.getMeetingLinkOrLocation()).append(".");
        }
        return sb.toString();
    }

    private StaffInterviewResponse toStaffResponse(Interview interview) {
        return toStaffResponse(interview, null);
    }

    private StaffInterviewResponse toStaffResponse(Interview interview, Long viewerUserId) {
        List<InterviewHistory> history = historyRepository.findAllByInterviewIdOrderByChangedAtDesc(interview.getId());
        List<InterviewFeedback> feedbacks = feedbackRepository.findAllByInterviewIdOrderBySubmittedAtDesc(interview.getId())
                .stream()
                .filter(fb -> fb.getStatus() == null
                        || fb.getStatus() == FeedbackStatus.SUBMITTED
                        || (viewerUserId != null && fb.getInterviewerUser().getId().equals(viewerUserId)))
                .toList();
        List<String> requiredSkills = interview.getApplication().getJob().getJobSkills().stream()
                .map(js -> js.getSkill().getName())
                .toList();
        List<String> candidateSkills = candidateSkillRepository
                .findAllByCandidateIdOrderBySkillNameAsc(interview.getApplication().getCandidate().getId())
                .stream()
                .map(cs -> cs.getSkill().getName())
                .toList();
        return StaffInterviewResponse.from(interview, history, feedbacks, requiredSkills, candidateSkills);
    }

    private static boolean isInterviewOnDate(Interview interview, LocalDate date) {
        ZoneId zone = StaffInterviewResponse.safeZone(interview.getTimeZone());
        LocalDate scheduledDate = interview.getScheduledAt().toInstant(ZoneOffset.UTC).atZone(zone).toLocalDate();
        return scheduledDate.equals(date);
    }

    private static boolean matchesInterviewQuery(Interview interview, String qLower) {
        String candidateName = interview.getApplication().getCandidate().getUser().getFullName().toLowerCase(Locale.ROOT);
        String jobTitle = interview.getApplication().getJob().getTitle().toLowerCase(Locale.ROOT);
        String interviewTitle = interview.getTitle().toLowerCase(Locale.ROOT);
        String companyName = interview.getApplication().getJob().getCompany().getName().toLowerCase(Locale.ROOT);
        return candidateName.contains(qLower)
                || jobTitle.contains(qLower)
                || interviewTitle.contains(qLower)
                || companyName.contains(qLower);
    }

    private static LocalDate parseOptionalDate(String dateIso) {
        String cleaned = trimToNull(dateIso);
        if (cleaned == null) return null;
        try {
            return LocalDate.parse(cleaned);
        } catch (DateTimeParseException ex) {
            throw new BadRequestException("Invalid date filter format. Expected YYYY-MM-DD.");
        }
    }

    private static ZoneId validateTimeZone(String rawZone) {
        if (rawZone == null || rawZone.isBlank()) {
            return ZoneId.of("Asia/Kolkata");
        }
        String trimmed = rawZone.trim();
        if ("Asia/Calcutta".equalsIgnoreCase(trimmed) || "Asia/Kolkata".equalsIgnoreCase(trimmed)) {
            return ZoneId.of("Asia/Kolkata");
        }
        try {
            return ZoneId.of(trimmed);
        } catch (DateTimeException ex) {
            throw new BadRequestException("Invalid IANA time zone: " + rawZone);
        }
    }

    private static Instant parseFutureInstant(String rawLocalDateTime, ZoneId zoneId) {
        if (rawLocalDateTime == null || rawLocalDateTime.isBlank()) {
            throw new BadRequestException("Interview date and time are required.");
        }
        LocalDateTime localDt;
        try {
            localDt = LocalDateTime.parse(rawLocalDateTime.trim());
        } catch (DateTimeParseException ex) {
            throw new BadRequestException("Invalid date and time format. Expected YYYY-MM-DDTHH:mm.");
        }
        Instant instant = ZonedDateTime.of(localDt, zoneId).toInstant();
        if (!instant.isAfter(Instant.now())) {
            throw new BadRequestException("Interview date and time must be in the future.");
        }
        return instant;
    }

    private static String formatInstantInZone(Instant instant, ZoneId zone) {
        String base = instant.atZone(zone).format(DISPLAY_FMT);
        if ("Asia/Kolkata".equals(zone.getId())) {
            return base + " IST (UTC+05:30, Asia/Kolkata)";
        }
        return base + " (" + zone.getId() + ")";
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
