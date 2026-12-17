package com.ats.recruitment.service;

import com.ats.recruitment.dto.request.ApplyJobRequest;
import com.ats.recruitment.dto.request.CreateApplicationNoteRequest;
import com.ats.recruitment.dto.request.UpdateApplicationStageRequest;
import com.ats.recruitment.dto.response.CandidateApplicationResponse;
import com.ats.recruitment.dto.response.RecruiterApplicationResponse;
import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.ApplicationNote;
import com.ats.recruitment.entity.ApplicationStatusHistory;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.CandidateSkill;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.EmailDeliveryEvent;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobModerationStatus;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.NotificationType;
import com.ats.recruitment.entity.Resume;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ConflictException;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.exception.TooManyRequestsException;
import com.ats.recruitment.repository.ApplicationNoteRepository;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.ApplicationStatusHistoryRepository;
import com.ats.recruitment.repository.CandidateSkillRepository;
import com.ats.recruitment.repository.EmailDeliveryEventRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.ResumeRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages candidate job applications, decision-support matching snapshots,
 * configurable pipeline stage transitions, status history, notifications, and private notes.
 */
@Service
public class ApplicationService {

    private static final Logger log = LoggerFactory.getLogger(ApplicationService.class);
    private static final int MAX_RETRY_EMAIL_ATTEMPTS_PER_WINDOW = 5;
    private static final Duration RETRY_EMAIL_RATE_WINDOW = Duration.ofMinutes(10);

    private final Map<Long, Deque<Instant>> retryEmailAttempts = new ConcurrentHashMap<>();

    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository historyRepository;
    private final ApplicationNoteRepository noteRepository;
    private final CandidateSkillRepository candidateSkillRepository;
    private final JobRepository jobRepository;
    private final ResumeRepository resumeRepository;
    private final UserRepository userRepository;
    private final ResumeService resumeService;
    private final JobService jobService;
    private final MatchingService matchingService;
    private final NotificationService notificationService;
    private final SystemSettingsService systemSettingsService;
    private final AuditLogService auditLogService;
    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;
    private final EmailDeliveryEventRepository emailDeliveryEventRepository;

    public ApplicationService(
            ApplicationRepository applicationRepository,
            ApplicationStatusHistoryRepository historyRepository,
            ApplicationNoteRepository noteRepository,
            CandidateSkillRepository candidateSkillRepository,
            JobRepository jobRepository,
            ResumeRepository resumeRepository,
            UserRepository userRepository,
            ResumeService resumeService,
            JobService jobService,
            MatchingService matchingService,
            NotificationService notificationService,
            SystemSettingsService systemSettingsService,
            AuditLogService auditLogService,
            EmailService emailService,
            EmailTemplateService emailTemplateService,
            EmailDeliveryEventRepository emailDeliveryEventRepository
    ) {
        this.applicationRepository = applicationRepository;
        this.historyRepository = historyRepository;
        this.noteRepository = noteRepository;
        this.candidateSkillRepository = candidateSkillRepository;
        this.jobRepository = jobRepository;
        this.resumeRepository = resumeRepository;
        this.userRepository = userRepository;
        this.resumeService = resumeService;
        this.jobService = jobService;
        this.matchingService = matchingService;
        this.notificationService = notificationService;
        this.systemSettingsService = systemSettingsService;
        this.auditLogService = auditLogService;
        this.emailService = emailService;
        this.emailTemplateService = emailTemplateService;
        this.emailDeliveryEventRepository = emailDeliveryEventRepository;
    }

    public List<String> getConfiguredStages() {
        return systemSettingsService.getPipelineStages();
    }

    @Transactional
    public CandidateApplicationResponse applyToJob(Long userId, ApplyJobRequest request) {
        Candidate candidate = resumeService.findOrCreateCandidate(userId);
        Job job = jobRepository.findWithDetailsById(request.jobId())
                .orElseThrow(() -> new ResourceNotFoundException("Job opening not found."));

        if (job.getStatus() != JobStatus.OPEN
                || !job.getCompany().isActive()
                || job.getCompany().getApprovalStatus() != CompanyApprovalStatus.APPROVED
                || job.getModerationStatus() == JobModerationStatus.HIDDEN_BY_ADMIN) {
            throw new BadRequestException("This job opening is not accepting applications.");
        }
        if (job.getApplicationDeadline() != null && job.getApplicationDeadline().isBefore(LocalDate.now())) {
            throw new BadRequestException("The application closing date for this job has passed.");
        }
        if (applicationRepository.existsByJobIdAndCandidateId(job.getId(), candidate.getId())) {
            throw new ConflictException("You have already applied to this job.");
        }

        Resume resume = resolveResumeForApplication(candidate.getId(), request.resumeId());
        List<String> configured = getConfiguredStages();
        String initialStage = configured.contains("APPLIED")
                ? "APPLIED"
                : (configured.isEmpty() ? "APPLIED" : configured.get(0));

        Application application = new Application();
        application.setJob(job);
        application.setCandidate(candidate);
        application.setResume(resume);
        // Never auto-reject based on match score; always start at initial pipeline stage
        application.setStatus(initialStage);
        // Resume-only application flow: cover letters are never captured or attached
        application.setCoverLetter(null);
        applyMatchSafely(application, job, candidate, resume);

        Application saved = applicationRepository.save(application);

        ApplicationStatusHistory initialHistory = new ApplicationStatusHistory();
        initialHistory.setApplication(saved);
        initialHistory.setFromStatus(null);
        initialHistory.setToStatus(initialStage);
        initialHistory.setChangedByUser(candidate.getUser());
        historyRepository.save(initialHistory);

        for (User recipient : jobService.resolveNotificationRecipients(job)) {
            notificationService.createNotification(
                    recipient,
                    NotificationType.NEW_APPLICATION,
                    "New application for " + job.getTitle(),
                    candidate.getUser().getFullName() + " applied to " + job.getTitle() + ".",
                    "JOB",
                    job.getId()
            );
        }

        try {
            emailService.sendEmailAsync(
                    candidate.getUser().getEmail(),
                    emailTemplateService.applicationConfirmation(
                            candidate.getUser().getFullName(),
                            job.getTitle(),
                            job.getCompany().getName(),
                            saved.getAppliedAt().toLocalDate().toString(),
                            emailService.getFrontendBaseUrl() + "/candidate/applications"
                    ),
                    "app-confirm-" + saved.getId()
            );
        } catch (Exception ignored) {
            // Email failure must never roll back a submitted application
        }

        return toCandidateResponse(saved);
    }

    @Transactional
    public List<CandidateApplicationResponse> listCandidateApplications(Long userId) {
        Candidate candidate = resumeService.findOrCreateCandidate(userId);
        return applicationRepository.findAllByCandidateIdOrderByAppliedAtDesc(candidate.getId()).stream()
                .map(this::toCandidateResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CandidateApplicationResponse getCandidateApplication(Long userId, Long applicationId) {
        Application application = applicationRepository.findWithDetailsById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found."));
        if (!application.getCandidate().getUser().getId().equals(userId)) {
            throw new ForbiddenException("You do not have permission to view this application.");
        }
        return toCandidateResponse(application);
    }

    @Transactional
    public CandidateApplicationResponse withdrawCandidateApplication(Long userId, Long applicationId) {
        Application application = applicationRepository.findWithDetailsById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found."));
        if (!application.getCandidate().getUser().getId().equals(userId)) {
            throw new ForbiddenException("You do not have permission to withdraw this application.");
        }
        if (!CandidateApplicationResponse.isWithdrawableStatus(application.getStatus())) {
            throw new BadRequestException(
                    "Application cannot be withdrawn once it is in stage " + application.getStatus() + "."
            );
        }

        String previousStage = application.getStatus();
        application.setStatus("WITHDRAWN");
        Application saved = applicationRepository.save(application);

        ApplicationStatusHistory history = new ApplicationStatusHistory();
        history.setApplication(saved);
        history.setFromStatus(previousStage);
        history.setToStatus("WITHDRAWN");
        history.setChangedByUser(saved.getCandidate().getUser());
        historyRepository.save(history);

        User ownerUser = jobService.resolvePrimaryOwnerUser(saved.getJob());
        if (ownerUser != null) {
            notificationService.createNotification(
                    ownerUser,
                    NotificationType.APPLICATION_STATUS,
                    "Application withdrawn for " + saved.getJob().getTitle(),
                    saved.getCandidate().getUser().getFullName() + " withdrew their application.",
                    "JOB",
                    saved.getJob().getId()
            );
        }

        auditLogService.record(
                saved.getCandidate().getUser(),
                "APPLICATION_WITHDRAWN",
                "APPLICATION",
                saved.getId(),
                "Candidate withdrew application #" + saved.getId() + " (" + previousStage + " -> WITHDRAWN)"
        );

        return toCandidateResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<RecruiterApplicationResponse> listManagedApplications(
            AuthenticatedUser currentUser,
            Long jobId,
            String statusFilter,
            String query,
            Double minMatch,
            String sortBy
    ) {
        List<Long> authorizedJobIds;
        if (jobId != null) {
            Job job = jobService.findApplicationAuthorizedJob(jobId, currentUser);
            authorizedJobIds = List.of(job.getId());
        } else {
            authorizedJobIds = jobService.listApplicationAuthorizedJobEntities(currentUser).stream()
                    .filter(Objects::nonNull)
                    .map(job -> job.getId())
                    .filter(Objects::nonNull)
                    .toList();
        }
        if (authorizedJobIds.isEmpty()) {
            return List.of();
        }

        String statusNorm = trimToNull(statusFilter);
        String qNorm = query == null ? null : trimToNull(query.toLowerCase(Locale.ROOT));
        Comparator<Application> comparator = resolveComparator(sortBy);

        return applicationRepository.findAllByJobIdInOrderByAppliedAtDesc(authorizedJobIds).stream()
                .filter(app -> statusNorm == null || app.getStatus().equalsIgnoreCase(statusNorm))
                .filter(app -> qNorm == null || matchesCandidateOrJobQuery(app, qNorm))
                .filter(app -> minMatch == null
                        || (app.getMatchPercentage() != null && app.getMatchPercentage().doubleValue() >= minMatch))
                .sorted(comparator)
                .map(this::toRecruiterResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RecruiterApplicationResponse> listJobApplications(
            Long jobId,
            AuthenticatedUser currentUser,
            String statusFilter,
            String query,
            Double minMatch,
            String sortBy
    ) {
        jobService.findApplicationAuthorizedJob(jobId, currentUser);
        String statusNorm = trimToNull(statusFilter);
        String qNorm = query == null ? null : trimToNull(query.toLowerCase(Locale.ROOT));

        Comparator<Application> comparator = resolveComparator(sortBy);

        return applicationRepository.findAllByJobIdOrderByAppliedAtDesc(jobId).stream()
                .filter(app -> statusNorm == null || app.getStatus().equalsIgnoreCase(statusNorm))
                .filter(app -> qNorm == null || matchesCandidateQuery(app, qNorm))
                .filter(app -> minMatch == null
                        || (app.getMatchPercentage() != null && app.getMatchPercentage().doubleValue() >= minMatch))
                .sorted(comparator)
                .map(this::toRecruiterResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public RecruiterApplicationResponse getManagedApplication(
            Long applicationId,
            AuthenticatedUser currentUser
    ) {
        Application application = findAuthorizedApplication(applicationId, currentUser);
        return toRecruiterResponse(application);
    }

    @Transactional
    public RecruiterApplicationResponse recalculateMatch(
            Long applicationId,
            AuthenticatedUser currentUser
    ) {
        Application application = findAuthorizedApplication(applicationId, currentUser);
        Job job = jobRepository.findWithDetailsById(application.getJob().getId())
                .orElse(application.getJob());
        Resume resume = application.getResume();
        if (resume == null) {
            resume = resumeRepository.findFirstByCandidateIdAndPrimaryTrue(application.getCandidate().getId())
                    .orElse(null);
        }
        applyMatchSafely(application, job, application.getCandidate(), resume);
        return toRecruiterResponse(applicationRepository.save(application));
    }

    @Transactional
    public RecruiterApplicationResponse updateApplicationStage(
            Long applicationId,
            UpdateApplicationStageRequest request,
            AuthenticatedUser currentUser
    ) {
        Application application = findAuthorizedApplication(applicationId, currentUser);
        String targetStage = request.stage().trim().toUpperCase(Locale.ROOT);

        List<String> configuredStages = getConfiguredStages().stream()
                .map(s -> s.trim().toUpperCase(Locale.ROOT))
                .toList();
        if (!configuredStages.contains(targetStage)) {
            throw new BadRequestException("Unsupported pipeline stage: " + request.stage());
        }
        if (targetStage.equalsIgnoreCase(application.getStatus())) {
            throw new BadRequestException("Application is already in stage " + targetStage + ".");
        }

        User actor = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        String previousStage = application.getStatus();
        application.setStatus(targetStage);
        Application saved = applicationRepository.save(application);

        String comment = trimToNull(request.internalNote());
        ApplicationStatusHistory history = new ApplicationStatusHistory();
        history.setApplication(saved);
        history.setFromStatus(previousStage);
        history.setToStatus(targetStage);
        history.setChangedByUser(actor);
        history.setInternalComment(comment);
        ApplicationStatusHistory savedHistory = historyRepository.save(history);

        if (comment != null) {
            ApplicationNote note = new ApplicationNote();
            note.setApplication(saved);
            note.setAuthorUser(actor);
            note.setContent(comment);
            noteRepository.save(note);
        }

        auditLogService.record(
                actor,
                "APPLICATION_STAGE_CHANGED",
                "APPLICATION",
                saved.getId(),
                "Application #" + saved.getId() + " (" + saved.getJob().getTitle() + ") moved "
                        + previousStage + " -> " + targetStage
        );

        if (!request.shouldNotifyCandidate()) {
            return toRecruiterResponse(
                    saved,
                    "NOT_REQUESTED",
                    "Status updated without candidate notifications.",
                    null
            );
        }

        NotificationType notifType = "INTERVIEW".equals(targetStage)
                ? NotificationType.INTERVIEW_SCHEDULED
                : NotificationType.APPLICATION_STATUS;
        String notifTitle = "INTERVIEW".equals(targetStage)
                ? "Interview stage reached for " + saved.getJob().getTitle()
                : "Application update for " + saved.getJob().getTitle();
        notificationService.createNotification(
                saved.getCandidate().getUser(),
                notifType,
                notifTitle,
                "Your application status moved from "
                        + formatCandidateStatusLabel(previousStage)
                        + " to "
                        + formatCandidateStatusLabel(targetStage)
                        + ".",
                "APPLICATION",
                saved.getId()
        );

        StageEmailOutcome emailOutcome = sendStageNotificationEmail(saved, savedHistory.getId(), targetStage, actor);
        return toRecruiterResponse(saved, emailOutcome.status(), emailOutcome.message(), emailOutcome.diagnostics());
    }

    @Transactional
    public RecruiterApplicationResponse retryStatusEmail(
            Long applicationId,
            AuthenticatedUser currentUser
    ) {
        Application application = findAuthorizedApplication(applicationId, currentUser);
        enforceRetryRateLimit(application.getId());
        User actor = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        List<ApplicationStatusHistory> history = historyRepository.findAllByApplicationIdOrderByChangedAtAsc(application.getId());
        Long latestHistoryId = 0L;
        if (!history.isEmpty()) {
            Long historyId = history.get(history.size() - 1).getId();
            if (historyId != null) {
                latestHistoryId = historyId;
            }
        }
        StageEmailOutcome emailOutcome = sendStageNotificationEmail(
                application,
                latestHistoryId,
                application.getStatus(),
                actor
        );
        return toRecruiterResponse(application, emailOutcome.status(), emailOutcome.message(), emailOutcome.diagnostics());
    }

    @Transactional
    public RecruiterApplicationResponse addInternalNote(
            Long applicationId,
            CreateApplicationNoteRequest request,
            AuthenticatedUser currentUser
    ) {
        Application application = findAuthorizedApplication(applicationId, currentUser);
        User actor = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        ApplicationNote note = new ApplicationNote();
        note.setApplication(application);
        note.setAuthorUser(actor);
        note.setContent(request.content().trim());
        noteRepository.save(note);

        return toRecruiterResponse(application);
    }

    private void applyMatchSafely(Application application, Job job, Candidate candidate, Resume resume) {
        try {
            MatchingService.MatchResult result = matchingService.evaluateMatch(job, candidate, resume);
            application.setMatchPercentage(result.matchPercentage());
            application.setMatchingSkillsSnapshot(
                    result.matchedSkills().isEmpty() ? null : String.join(", ", result.matchedSkills())
            );
            application.setMissingSkillsSnapshot(
                    result.missingSkills().isEmpty() ? null : String.join(", ", result.missingSkills())
            );
            application.setMatchExplanation(result.explanation());
        } catch (Exception ex) {
            log.warn("Candidate match scoring failed for jobId={} ({})", job.getId(), ex.getClass().getSimpleName());
            application.setMatchPercentage(BigDecimal.ZERO);
            application.setMatchExplanation("Match score unavailable; please review candidate profile and resume directly.");
        }
    }

    private Application findAuthorizedApplication(Long applicationId, AuthenticatedUser currentUser) {
        Application application = applicationRepository.findWithDetailsById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found."));
        try {
            jobService.findApplicationAuthorizedJob(application.getJob().getId(), currentUser);
        } catch (ForbiddenException ex) {
            throw new ForbiddenException("You do not have permission to review this application.");
        }
        return application;
    }

    private Resume resolveResumeForApplication(Long candidateId, Long requestedResumeId) {
        if (requestedResumeId != null) {
            return resumeRepository.findByIdAndCandidateId(requestedResumeId, candidateId)
                    .orElseThrow(() -> new ForbiddenException("Selected resume does not belong to your account."));
        }
        return resumeRepository.findFirstByCandidateIdAndPrimaryTrue(candidateId)
                .or(() -> resumeRepository.findAllByCandidateIdOrderByUploadedAtDesc(candidateId).stream().findFirst())
                .orElseThrow(() -> new BadRequestException(
                        "A PDF resume is required to apply. Please upload your resume first."
                ));
    }

    private CandidateApplicationResponse toCandidateResponse(Application application) {
        List<ApplicationStatusHistory> history =
                historyRepository.findAllByApplicationIdOrderByChangedAtAsc(application.getId());
        return CandidateApplicationResponse.from(application, history);
    }

    private RecruiterApplicationResponse toRecruiterResponse(Application application) {
        Optional<EmailDeliveryEvent> latestEmailOpt = emailDeliveryEventRepository
                .findFirstByApplicationIdOrderByCreatedAtDesc(application.getId());
        if (latestEmailOpt.isPresent()) {
            EmailDeliveryEvent ev = latestEmailOpt.get();
            RecruiterApplicationResponse.EmailDiagnostics diag = new RecruiterApplicationResponse.EmailDiagnostics(
                    ev.getStatus().name(),
                    ev.getRecipientEmail(),
                    ev.getProviderHost(),
                    ev.getProviderMessageId(),
                    ev.getProviderResponse(),
                    ev.getDiagnosticCode(),
                    ev.getLastEventAt() != null ? ev.getLastEventAt() : ev.getUpdatedAt()
            );
            return toRecruiterResponse(application, ev.getStatus().name(), ev.getDiagnosticMessage(), diag);
        }
        return toRecruiterResponse(application, null, null, null);
    }

    private RecruiterApplicationResponse toRecruiterResponse(
            Application application,
            String emailNotificationStatus,
            String emailNotificationMessage,
            RecruiterApplicationResponse.EmailDiagnostics emailDiagnostics
    ) {
        List<CandidateSkill> candidateSkills = candidateSkillRepository
                .findAllByCandidateIdOrderBySkillNameAsc(application.getCandidate().getId());
        List<ApplicationStatusHistory> history = historyRepository
                .findAllByApplicationIdOrderByChangedAtAsc(application.getId());
        List<ApplicationNote> notes = noteRepository
                .findAllByApplicationIdOrderByCreatedAtDesc(application.getId());
        return RecruiterApplicationResponse.from(
                application,
                candidateSkills,
                history,
                notes,
                emailNotificationStatus,
                emailNotificationMessage,
                emailDiagnostics
        );
    }

    private record StageEmailOutcome(
            String status,
            String message,
            RecruiterApplicationResponse.EmailDiagnostics diagnostics
    ) {
    }

    private void enforceRetryRateLimit(Long applicationId) {
        Instant now = Instant.now();
        Instant cutoff = now.minus(RETRY_EMAIL_RATE_WINDOW);
        Deque<Instant> timestamps = retryEmailAttempts.computeIfAbsent(applicationId, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.removeFirst();
            }
            if (timestamps.size() >= MAX_RETRY_EMAIL_ATTEMPTS_PER_WINDOW) {
                throw new TooManyRequestsException(
                        "Too many status email retry attempts for this application. Please wait a few minutes and try again."
                );
            }
            timestamps.addLast(now);
        }
    }

    private StageEmailOutcome sendStageNotificationEmail(
            Application application,
            Long historyId,
            String stage,
            User actor
    ) {
        User candidateUser = application.getCandidate() != null ? application.getCandidate().getUser() : null;
        if (candidateUser != null && candidateUser.getId() != null) {
            candidateUser = userRepository.findById(candidateUser.getId()).orElse(candidateUser);
        }
        String candidateEmail = candidateUser != null ? trimToNull(candidateUser.getEmail()) : null;
        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);

        if (candidateEmail == null || !candidateEmail.contains("@")) {
            EmailDeliveryEvent skippedEvent = persistDeliveryEvent(
                    application,
                    historyId,
                    candidateEmail != null ? candidateEmail : "missing",
                    "Application update: " + application.getJob().getTitle(),
                    null,
                    EmailDeliveryState.SKIPPED_NO_EMAIL,
                    "NO_RECIPIENT",
                    "In-app notification sent, but no verified candidate email is available.",
                    null,
                    nowUtc
            );
            auditLogService.record(
                    actor,
                    "APPLICATION_STATUS_EMAIL_SKIPPED",
                    "APPLICATION",
                    application.getId(),
                    "Skipped status email for application #" + application.getId() + ": no verified candidate email."
            );
            return new StageEmailOutcome(
                    "SKIPPED_NO_EMAIL",
                    skippedEvent.getDiagnosticMessage(),
                    new RecruiterApplicationResponse.EmailDiagnostics(
                            "SKIPPED_NO_EMAIL", null, null, null, null, "NO_RECIPIENT", nowUtc
                    )
            );
        }

        String dedupeKey = "app-status-" + application.getId() + "-history-" + historyId;
        Optional<EmailDeliveryEvent> priorAccepted = emailDeliveryEventRepository
                .findFirstByDedupeKeyAndRecipientEmailIgnoreCaseOrderByCreatedAtDesc(dedupeKey, candidateEmail)
                .filter(ev -> ev.getStatus() == EmailDeliveryState.ACCEPTED_BY_PROVIDER
                        || ev.getStatus() == EmailDeliveryState.DELIVERED);
        if (priorAccepted.isPresent()) {
            EmailDeliveryEvent existing = priorAccepted.get();
            String existingStatus = existing.getStatus().name();
            auditLogService.record(
                    actor,
                    "APPLICATION_STATUS_EMAIL_DEDUPLICATED",
                    "APPLICATION",
                    application.getId(),
                    "Suppressed duplicate status email (" + existingStatus + ") for application #" + application.getId()
            );
            return new StageEmailOutcome(
                    existingStatus,
                    "Duplicate email suppressed (already "
                            + (existing.getStatus() == EmailDeliveryState.DELIVERED
                                ? "delivered"
                                : "accepted by mail provider")
                            + " for " + candidateEmail + ")."
                            + (existing.getStatus() == EmailDeliveryState.ACCEPTED_BY_PROVIDER
                                ? " Final inbox delivery can take time and depends on the recipient's mail system."
                                : ""),
                    new RecruiterApplicationResponse.EmailDiagnostics(
                            existingStatus,
                            existing.getRecipientEmail(),
                            existing.getProviderHost(),
                            existing.getProviderMessageId(),
                            existing.getProviderResponse(),
                            "DEDUPLICATED",
                            existing.getLastEventAt() != null ? existing.getLastEventAt() : existing.getUpdatedAt()
                    )
            );
        }

        String companyName = application.getJob().getCompany() != null
                ? application.getJob().getCompany().getName()
                : "TalentPulse Hiring Team";
        String statusLabel = formatCandidateStatusLabel(stage);
        String nextSteps = resolveStageNextSteps(stage);
        String candidateName = candidateUser != null && trimToNull(candidateUser.getFullName()) != null
                ? candidateUser.getFullName()
                : "Candidate";
        EmailTemplateService.EmailContent emailContent = emailTemplateService.applicationStatusUpdated(
                candidateName,
                application.getJob().getTitle(),
                companyName,
                statusLabel,
                nextSteps,
                emailService.getFrontendBaseUrl() + "/candidate/applications"
        );

        try {
            // Prior DB check above already guards against duplicate ACCEPTED_BY_PROVIDER/DELIVERED sends.
            // Clear any in-memory dedupe entry so legitimate retries after BOUNCED/DEFERRED/FAILED are never suppressed.
            emailService.clearDedupeKey(dedupeKey, candidateEmail);
            EmailService.EmailDeliveryResult result = emailService.sendEmailWithOutcome(
                    candidateEmail,
                    emailContent,
                    dedupeKey
            );
            EmailDeliveryState persistedState = resolvePersistedState(result);
            String outcomeStatus = persistedState.name();
            String messageText = buildStageOutcomeMessage(statusLabel, candidateEmail, result, persistedState);

            EmailDeliveryEvent savedEvent = persistDeliveryEvent(
                    application,
                    historyId,
                    result != null && result.recipient() != null ? result.recipient() : candidateEmail,
                    emailContent.subject(),
                    result,
                    persistedState,
                    result != null ? result.diagnosticCode() : "SMTP_ERROR",
                    messageText,
                    dedupeKey,
                    nowUtc
            );

            log.info("flow='application-status-email' applicationId={} historyId={} stage='{}' recipient='{}' status='{}' diagnosticCode='{}' messageId='{}' response='{}'",
                    application.getId(), historyId, stage, savedEvent.getRecipientEmail(), persistedState,
                    savedEvent.getDiagnosticCode(), savedEvent.getProviderMessageId(), savedEvent.getProviderResponse());

            RecruiterApplicationResponse.EmailDiagnostics diagnostics = new RecruiterApplicationResponse.EmailDiagnostics(
                    outcomeStatus,
                    savedEvent.getRecipientEmail(),
                    savedEvent.getProviderHost(),
                    savedEvent.getProviderMessageId(),
                    savedEvent.getProviderResponse(),
                    savedEvent.getDiagnosticCode(),
                    savedEvent.getLastEventAt()
            );

            switch (persistedState) {
                case DELIVERED -> auditLogService.record(
                        actor,
                        "APPLICATION_STATUS_EMAIL_DELIVERED",
                        "APPLICATION",
                        application.getId(),
                        "Status email (" + statusLabel + ") confirmed delivered to " + candidateEmail
                                + " messageId=" + savedEvent.getProviderMessageId()
                );
                case ACCEPTED_BY_PROVIDER -> {
                    boolean deduplicated = result != null && "DEDUPLICATED".equals(result.diagnosticCode());
                    auditLogService.record(
                            actor,
                            deduplicated ? "APPLICATION_STATUS_EMAIL_DEDUPLICATED" : "APPLICATION_STATUS_EMAIL_ACCEPTED",
                            "APPLICATION",
                            application.getId(),
                            deduplicated
                                    ? "Suppressed duplicate status email (" + statusLabel + ") for application #" + application.getId()
                                    : "Status email (" + statusLabel + ") accepted by " + savedEvent.getProviderHost()
                                            + " for " + candidateEmail + " messageId=" + savedEvent.getProviderMessageId()
                                            + " response=" + savedEvent.getProviderResponse()
                    );
                }
                case DRY_RUN -> auditLogService.record(
                        actor,
                        "APPLICATION_STATUS_EMAIL_DRY_RUN",
                        "APPLICATION",
                        application.getId(),
                        "Candidate status email dry-run for application #" + application.getId() + " (" + statusLabel + ")"
                );
                default -> auditLogService.record(
                        actor,
                        "APPLICATION_STATUS_EMAIL_FAILED",
                        "APPLICATION",
                        application.getId(),
                        "Status email failed (" + savedEvent.getDiagnosticCode() + ") for " + candidateEmail
                                + " on application #" + application.getId()
                );
            }
            return new StageEmailOutcome(outcomeStatus, messageText, diagnostics);
        } catch (Exception ex) {
            EmailDeliveryEvent failedEvent = persistDeliveryEvent(
                    application,
                    historyId,
                    candidateEmail,
                    emailContent.subject(),
                    null,
                    EmailDeliveryState.FAILED,
                    ex.getClass().getSimpleName(),
                    "Status updated and in-app notification sent, but email delivery failed. You can retry safely.",
                    dedupeKey,
                    nowUtc
            );
            auditLogService.record(
                    actor,
                    "APPLICATION_STATUS_EMAIL_FAILED",
                    "APPLICATION",
                    application.getId(),
                    "Candidate status email failed (" + ex.getClass().getSimpleName() + ") for application #" + application.getId()
            );
            return new StageEmailOutcome(
                    "FAILED",
                    failedEvent.getDiagnosticMessage(),
                    new RecruiterApplicationResponse.EmailDiagnostics(
                            "FAILED", candidateEmail, null, null, null, ex.getClass().getSimpleName(), nowUtc
                    )
            );
        }
    }

    private EmailDeliveryEvent persistDeliveryEvent(
            Application application,
            Long historyId,
            String recipientEmail,
            String subject,
            EmailService.EmailDeliveryResult result,
            EmailDeliveryState state,
            String diagnosticCode,
            String diagnosticMessage,
            String dedupeKey,
            LocalDateTime eventTime
    ) {
        EmailDeliveryEvent event = new EmailDeliveryEvent();
        event.setApplication(application);
        event.setHistoryId(historyId);
        event.setRecipientEmail(recipientEmail);
        event.setSubject(subject != null && subject.length() > 250 ? subject.substring(0, 250) : (subject != null ? subject : "Application Update"));
        event.setProviderName(emailService.getProviderName() != null ? emailService.getProviderName() : "smtp");
        event.setProviderHost(result != null ? result.providerHost() : null);
        event.setProviderMessageId(result != null ? result.messageId() : null);
        event.setDedupeKey(dedupeKey);
        event.setStatus(state);
        event.setDiagnosticCode(diagnosticCode);
        event.setDiagnosticMessage(diagnosticMessage != null && diagnosticMessage.length() > 490
                ? diagnosticMessage.substring(0, 490)
                : diagnosticMessage);
        event.setProviderResponse(result != null ? result.providerResponse() : null);
        event.setLastEventAt(eventTime);
        return emailDeliveryEventRepository.save(event);
    }

    private static EmailDeliveryState resolvePersistedState(EmailService.EmailDeliveryResult result) {
        if (result == null) {
            return EmailDeliveryState.FAILED;
        }
        if (result.state() == EmailDeliveryState.DEDUPLICATED) {
            return EmailDeliveryState.ACCEPTED_BY_PROVIDER;
        }
        if (result.state() != null) {
            return result.state();
        }
        if (result.dryRun()) {
            return EmailDeliveryState.DRY_RUN;
        }
        return result.delivered() ? EmailDeliveryState.ACCEPTED_BY_PROVIDER : EmailDeliveryState.FAILED;
    }

    private static String buildStageOutcomeMessage(
            String statusLabel,
            String candidateEmail,
            EmailService.EmailDeliveryResult result,
            EmailDeliveryState state
    ) {
        if (state == EmailDeliveryState.DELIVERED) {
            return "Status updated to " + statusLabel + ". In-app notification sent and email delivered to " + candidateEmail + ".";
        }
        if (state == EmailDeliveryState.ACCEPTED_BY_PROVIDER) {
            boolean deduplicated = result != null && "DEDUPLICATED".equals(result.diagnosticCode());
            if (deduplicated) {
                return "Status is " + statusLabel + ". Duplicate email suppressed (already accepted by mail provider for "
                        + candidateEmail + "). Final inbox delivery can take time and depends on the recipient's mail system.";
            }
            String hostLabel = result != null && result.providerHost() != null ? result.providerHost() : "mail provider";
            return "Status updated to " + statusLabel + ". In-app notification sent. Accepted by mail provider (" + hostLabel
                    + ") for " + candidateEmail + ". Final inbox delivery can take time and depends on the recipient's mail system.";
        }
        if (state == EmailDeliveryState.DRY_RUN) {
            return "Status updated to " + statusLabel + " and in-app notification sent. Email was not sent (SMTP dry-run mode).";
        }
        String diag = result != null && result.diagnosticCode() != null ? result.diagnosticCode() : "SMTP_ERROR";
        String detail = result != null && result.message() != null ? result.message() : "Mail provider rejected delivery.";
        return "Status updated and in-app notification sent, but email to " + candidateEmail
                + " failed (" + diag + ": " + detail + "). You can retry safely.";
    }

    private static String formatCandidateStatusLabel(String stage) {
        if (stage == null) return "Updated";
        return switch (stage.trim().toUpperCase(Locale.ROOT)) {
            case "APPLIED", "SUBMITTED" -> "Submitted";
            case "SCREENING", "UNDER_REVIEW" -> "Under Review";
            case "SHORTLISTED" -> "Shortlisted";
            case "INTERVIEW" -> "Interview";
            case "OFFER" -> "Offer";
            case "HIRED" -> "Hired";
            case "REJECTED" -> "Rejected";
            case "WITHDRAWN" -> "Withdrawn";
            default -> stage;
        };
    }

    private static String resolveStageNextSteps(String stage) {
        if (stage == null) {
            return "Sign in to TalentPulse ATS to view the latest details on your application.";
        }
        return switch (stage.trim().toUpperCase(Locale.ROOT)) {
            case "APPLIED", "SUBMITTED" -> "Your application is submitted and awaiting review by the recruiting team. You can track updates in TalentPulse ATS.";
            case "SCREENING", "UNDER_REVIEW" -> "Our recruiting team is reviewing your profile and qualifications. We will keep you updated as your application progresses.";
            case "SHORTLISTED" -> "Congratulations! Your application has been shortlisted. Our recruiting team will reach out with upcoming steps soon.";
            case "INTERVIEW" -> "Your application has moved to the interview stage. Watch your TalentPulse ATS Interview Schedule and email for session details.";
            case "OFFER" -> "An offer update is in progress for your application. Please check your TalentPulse ATS dashboard for offer details.";
            case "HIRED" -> "Congratulations! You have been selected for this role. Our team will follow up with onboarding details shortly.";
            case "REJECTED" -> "Thank you for taking the time to apply. While your application was not selected to move forward, we encourage you to explore other openings on TalentPulse ATS.";
            default -> "Sign in to your TalentPulse ATS dashboard to view your updated application status.";
        };
    }

    private static Comparator<Application> resolveComparator(String sortBy) {
        if (sortBy == null) {
            return Comparator.comparing(ApplicationService::resolveAppliedAt).reversed();
        }
        return switch (sortBy.trim().toLowerCase(Locale.ROOT)) {
            case "match_desc" -> Comparator.comparing(ApplicationService::resolveMatchPercentage)
                    .reversed().thenComparing(ApplicationService::resolveAppliedAt, Comparator.reverseOrder());
            case "match_asc" -> Comparator.comparing(ApplicationService::resolveMatchPercentage)
                    .thenComparing(ApplicationService::resolveAppliedAt, Comparator.reverseOrder());
            case "applied_asc" -> Comparator.comparing(ApplicationService::resolveAppliedAt);
            case "experience_desc" -> Comparator.comparing(ApplicationService::resolveYearsOfExperience)
                    .reversed().thenComparing(ApplicationService::resolveAppliedAt, Comparator.reverseOrder());
            default -> Comparator.comparing(ApplicationService::resolveAppliedAt).reversed();
        };
    }

    private static LocalDateTime resolveAppliedAt(Application application) {
        return application != null && application.getAppliedAt() != null
                ? application.getAppliedAt()
                : LocalDateTime.MIN;
    }

    private static BigDecimal resolveMatchPercentage(Application application) {
        return application != null && application.getMatchPercentage() != null
                ? application.getMatchPercentage()
                : BigDecimal.ZERO;
    }

    private static int resolveYearsOfExperience(Application application) {
        if (application == null || application.getCandidate() == null
                || application.getCandidate().getYearsOfExperience() == null) {
            return 0;
        }
        return application.getCandidate().getYearsOfExperience();
    }

    private static boolean matchesCandidateQuery(Application app, String qNorm) {
        String name = app.getCandidate().getUser().getFullName();
        String email = app.getCandidate().getUser().getEmail();
        return (name != null && name.toLowerCase(Locale.ROOT).contains(qNorm))
                || (email != null && email.toLowerCase(Locale.ROOT).contains(qNorm));
    }

    private static boolean matchesCandidateOrJobQuery(Application app, String qNorm) {
        if (matchesCandidateQuery(app, qNorm)) {
            return true;
        }
        String jobTitle = app.getJob() != null ? app.getJob().getTitle() : null;
        return jobTitle != null && jobTitle.toLowerCase(Locale.ROOT).contains(qNorm);
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
