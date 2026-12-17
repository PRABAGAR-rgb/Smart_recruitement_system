package com.ats.recruitment.service;

import com.ats.recruitment.dto.request.ConfirmAccountDeletionRequest;
import com.ats.recruitment.dto.request.RequestAccountDeletionRequest;
import com.ats.recruitment.dto.response.AccountDeletionStatusResponse;
import com.ats.recruitment.dto.response.RecruiterApplicationResponse;
import com.ats.recruitment.entity.AccountDeletionRequest;
import com.ats.recruitment.entity.AccountDeletionStatus;
import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.EmailDeliveryEvent;
import com.ats.recruitment.entity.Resume;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.exception.MailDeliveryException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.exception.TooManyRequestsException;
import com.ats.recruitment.repository.AccountDeletionRequestRepository;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.CandidateSkillRepository;
import com.ats.recruitment.repository.EmailChangeRequestRepository;
import com.ats.recruitment.repository.EmailDeliveryEventRepository;
import com.ats.recruitment.repository.NotificationRepository;
import com.ats.recruitment.repository.ResumeRepository;
import com.ats.recruitment.repository.SavedJobRepository;
import com.ats.recruitment.repository.SupportTicketRepository;
import com.ats.recruitment.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles secure, reauthenticated, email-confirmed candidate account deletion and anonymization.
 */
@Service
public class AccountDeletionService {

    private static final Logger log = LoggerFactory.getLogger(AccountDeletionService.class);
    private static final int EXPIRY_MINUTES = 15;
    private static final int RATE_LIMIT_MAX_ATTEMPTS = 5;
    private static final Duration RATE_LIMIT_WINDOW = Duration.ofMinutes(10);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final CandidateRepository candidateRepository;
    private final ResumeRepository resumeRepository;
    private final ApplicationRepository applicationRepository;
    private final CandidateSkillRepository candidateSkillRepository;
    private final SavedJobRepository savedJobRepository;
    private final NotificationRepository notificationRepository;
    private final EmailChangeRequestRepository emailChangeRequestRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final AccountDeletionRequestRepository deletionRepository;
    private final EmailDeliveryEventRepository emailDeliveryEventRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;
    private final AuditLogService auditLogService;
    private final Map<Long, Deque<Instant>> requestTimestampsByUser = new ConcurrentHashMap<>();

    public AccountDeletionService(
            UserRepository userRepository,
            CandidateRepository candidateRepository,
            ResumeRepository resumeRepository,
            ApplicationRepository applicationRepository,
            CandidateSkillRepository candidateSkillRepository,
            SavedJobRepository savedJobRepository,
            NotificationRepository notificationRepository,
            EmailChangeRequestRepository emailChangeRequestRepository,
            SupportTicketRepository supportTicketRepository,
            AccountDeletionRequestRepository deletionRepository,
            EmailDeliveryEventRepository emailDeliveryEventRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            EmailTemplateService emailTemplateService,
            AuditLogService auditLogService
    ) {
        this.userRepository = userRepository;
        this.candidateRepository = candidateRepository;
        this.resumeRepository = resumeRepository;
        this.applicationRepository = applicationRepository;
        this.candidateSkillRepository = candidateSkillRepository;
        this.savedJobRepository = savedJobRepository;
        this.notificationRepository = notificationRepository;
        this.emailChangeRequestRepository = emailChangeRequestRepository;
        this.supportTicketRepository = supportTicketRepository;
        this.deletionRepository = deletionRepository;
        this.emailDeliveryEventRepository = emailDeliveryEventRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.emailTemplateService = emailTemplateService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public AccountDeletionStatusResponse getStatus(Long userId) {
        User user = requireCandidateUser(userId);
        var pendingOpt = deletionRepository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(
                userId, AccountDeletionStatus.PENDING
        );
        if (pendingOpt.isEmpty()) {
            return new AccountDeletionStatusResponse(false, user.getEmail(), null, null);
        }
        AccountDeletionRequest pending = pendingOpt.get();
        if (pending.getExpiresAt().isBefore(LocalDateTime.now(ZoneOffset.UTC))) {
            pending.setStatus(AccountDeletionStatus.EXPIRED);
            deletionRepository.save(pending);
            return new AccountDeletionStatusResponse(false, user.getEmail(), AccountDeletionStatus.EXPIRED, null);
        }
        var latestEventOpt = emailDeliveryEventRepository
                .findFirstByRecipientEmailIgnoreCaseAndSubjectOrderByCreatedAtDesc(
                        user.getEmail(),
                        "Confirm TalentPulse ATS account deletion"
                );
        if (latestEventOpt.isPresent()) {
            EmailDeliveryEvent ev = latestEventOpt.get();
            String state = ev.getStatus().name();
            String host = ev.getProviderHost() != null ? ev.getProviderHost() : "mail provider";
            String msg = formatDeliveryStatusMessage(state, host, user.getEmail());
            return new AccountDeletionStatusResponse(
                    true,
                    user.getEmail(),
                    pending.getStatus(),
                    pending.getExpiresAt(),
                    state,
                    msg,
                    new RecruiterApplicationResponse.EmailDiagnostics(
                            state,
                            ev.getRecipientEmail(),
                            ev.getProviderHost(),
                            ev.getProviderMessageId(),
                            ev.getProviderResponse(),
                            ev.getDiagnosticCode(),
                            ev.getLastEventAt() != null ? ev.getLastEventAt() : ev.getUpdatedAt()
                    )
            );
        }
        return new AccountDeletionStatusResponse(true, user.getEmail(), pending.getStatus(), pending.getExpiresAt());
    }

    @Transactional
    public AccountDeletionStatusResponse requestDeletion(Long userId, RequestAccountDeletionRequest request) {
        User user = requireCandidateUser(userId);
        if (user.getPasswordHash() == null || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Incorrect password. Please re-enter your current password.");
        }
        if (!"DELETE".equalsIgnoreCase(request.confirmationText().trim())) {
            throw new BadRequestException("Please type DELETE to confirm permanent account deletion.");
        }
        enforceRateLimit(userId);

        deletionRepository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, AccountDeletionStatus.PENDING)
                .ifPresent(existing -> {
                    existing.setStatus(AccountDeletionStatus.CANCELLED);
                    existing.setCancelledAt(LocalDateTime.now(ZoneOffset.UTC));
                    deletionRepository.save(existing);
                });

        String code = generateSixDigitCode();
        AccountDeletionRequest entity = new AccountDeletionRequest();
        entity.setUser(user);
        entity.setCodeHash(sha256(code));
        entity.setStatus(AccountDeletionStatus.PENDING);
        entity.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(EXPIRY_MINUTES));
        AccountDeletionRequest saved = deletionRepository.save(entity);

        EmailService.EmailDeliveryResult result = sendDeletionConfirmationEmail(user, saved, code);
        auditLogService.record(
                user,
                "CANDIDATE_ACCOUNT_DELETION_REQUESTED",
                "USER",
                user.getId(),
                "Candidate requested email confirmation for account deletion."
        );

        return buildPendingResponse(user, saved, result);
    }

    @Transactional
    public AccountDeletionStatusResponse resendDeletionCode(Long userId) {
        User user = requireCandidateUser(userId);
        AccountDeletionRequest pending = deletionRepository
                .findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, AccountDeletionStatus.PENDING)
                .orElseThrow(() -> new BadRequestException("No pending account deletion request found."));
        enforceRateLimit(userId);

        String code = generateSixDigitCode();
        pending.setCodeHash(sha256(code));
        pending.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(EXPIRY_MINUTES));
        AccountDeletionRequest saved = deletionRepository.save(pending);

        EmailService.EmailDeliveryResult result = sendDeletionConfirmationEmail(user, saved, code);
        auditLogService.record(
                user,
                "CANDIDATE_ACCOUNT_DELETION_RESENT",
                "USER",
                user.getId(),
                "Candidate resent account deletion confirmation email."
        );
        return buildPendingResponse(user, saved, result);
    }

    @Transactional
    public AccountDeletionStatusResponse cancelDeletion(Long userId) {
        User user = requireCandidateUser(userId);
        AccountDeletionRequest pending = deletionRepository
                .findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, AccountDeletionStatus.PENDING)
                .orElseThrow(() -> new BadRequestException("No pending account deletion request to cancel."));

        pending.setStatus(AccountDeletionStatus.CANCELLED);
        pending.setCancelledAt(LocalDateTime.now(ZoneOffset.UTC));
        deletionRepository.save(pending);

        auditLogService.record(
                user,
                "CANDIDATE_ACCOUNT_DELETION_CANCELLED",
                "USER",
                user.getId(),
                "Candidate cancelled pending account deletion."
        );
        return new AccountDeletionStatusResponse(false, user.getEmail(), AccountDeletionStatus.CANCELLED, null);
    }

    @Transactional
    public void confirmAndDeleteAccount(Long userId, ConfirmAccountDeletionRequest request) {
        User user = requireCandidateUser(userId);
        AccountDeletionRequest pending = deletionRepository
                .findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, AccountDeletionStatus.PENDING)
                .orElseThrow(() -> new BadRequestException("No pending account deletion request found."));

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (pending.getExpiresAt().isBefore(now)) {
            pending.setStatus(AccountDeletionStatus.EXPIRED);
            deletionRepository.save(pending);
            throw new BadRequestException("Confirmation code has expired. Please request a new confirmation email.");
        }

        String submittedHash = sha256(request.code().trim());
        if (!MessageDigest.isEqual(
                submittedHash.getBytes(StandardCharsets.UTF_8),
                pending.getCodeHash().getBytes(StandardCharsets.UTF_8)
        )) {
            throw new BadRequestException("Invalid confirmation code. Please check your email and try again.");
        }

        // Mark completed first to prevent duplicate execution on retries
        pending.setStatus(AccountDeletionStatus.COMPLETED);
        pending.setCompletedAt(now);
        deletionRepository.saveAndFlush(pending);

        String originalName = user.getFullName();
        String originalEmail = user.getEmail();

        Candidate candidate = candidateRepository.findByUserId(userId).orElse(null);
        if (candidate != null) {
            deleteFileSafely(candidate.getProfilePicturePath());
            candidate.setProfilePicturePath(null);
            candidate.setProfilePictureContentType(null);
            candidate.setPhone(null);
            candidate.setLocation(null);
            candidate.setHeadline(null);
            candidate.setSummary(null);
            candidate.setEducation(null);
            candidate.setCertifications(null);
            candidate.setLinkedinUrl(null);
            candidate.setPortfolioUrl(null);
            candidate.setYearsOfExperience(null);
            candidate.setNotifyApplicationUpdates(false);
            candidate.setNotifyInterviewInvites(false);
            candidate.setNotifyRecruiterMessages(false);
            candidateRepository.save(candidate);

            List<Application> applications = applicationRepository.findAllByCandidateIdOrderByAppliedAtDesc(candidate.getId());
            for (Application app : applications) {
                app.setResume(null);
                app.setCoverLetter(null);
                app.setMatchingSkillsSnapshot(null);
                app.setMissingSkillsSnapshot(null);
            }
            applicationRepository.saveAll(applications);

            List<Resume> resumes = resumeRepository.findAllByCandidateIdOrderByUploadedAtDesc(candidate.getId());
            for (Resume resume : resumes) {
                deleteFileSafely(resume.getStoredFilePath());
            }
            resumeRepository.deleteAll(resumes);

            savedJobRepository.deleteAllByCandidateId(candidate.getId());
            candidateSkillRepository.deleteAllByCandidateId(candidate.getId());
        }

        notificationRepository.deleteAllByUserId(userId);
        emailChangeRequestRepository.deleteAllByUserId(userId);
        supportTicketRepository.deleteAllByUserId(userId);

        user.setFullName("Deleted Candidate");
        user.setUsername(null);
        user.setEmail("deleted-candidate-" + userId + "@anonymized.local");
        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setActive(false);
        userRepository.save(user);

        auditLogService.record(
                user,
                "CANDIDATE_ACCOUNT_DELETED",
                "USER",
                userId,
                "Candidate account #" + userId + " confirmed deletion, sessions revoked, files removed, and PII anonymized."
        );

        try {
            if (originalEmail != null && !originalEmail.isBlank()) {
                emailService.sendEmailWithOutcome(
                        originalEmail,
                        emailTemplateService.accountDeletionCompleted(originalName, originalEmail),
                        "account-deleted-" + pending.getId()
                );
            }
        } catch (Exception ignored) {
            // Never roll back completed account deletion if completion notice fails
        }
    }

    private User requireCandidateUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        if (user.getRole() != Role.CANDIDATE) {
            throw new ForbiddenException("Only candidate accounts can use candidate account deletion.");
        }
        if (!user.isActive()) {
            throw new ForbiddenException("This account is already deactivated.");
        }
        if (user.getEmail() == null || user.getEmail().isBlank() || !user.getEmail().contains("@")) {
            throw new BadRequestException("A verified account email address is required before deleting your account.");
        }
        return user;
    }

    private void enforceRateLimit(Long userId) {
        Instant now = Instant.now();
        Instant cutoff = now.minus(RATE_LIMIT_WINDOW);
        Deque<Instant> timestamps = requestTimestampsByUser.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= RATE_LIMIT_MAX_ATTEMPTS) {
                throw new TooManyRequestsException(
                        "Too many deletion confirmation attempts. Please wait a few minutes before trying again."
                );
            }
            timestamps.addLast(now);
        }
    }

    private AccountDeletionStatusResponse buildPendingResponse(
            User user,
            AccountDeletionRequest saved,
            EmailService.EmailDeliveryResult result
    ) {
        String state = (result != null && result.state() != null)
                ? result.state().name()
                : EmailDeliveryState.ACCEPTED_BY_PROVIDER.name();
        String host = (result != null && result.providerHost() != null) ? result.providerHost() : "mail provider";
        String msg = formatDeliveryStatusMessage(state, host, user.getEmail());
        RecruiterApplicationResponse.EmailDiagnostics diagnostics = new RecruiterApplicationResponse.EmailDiagnostics(
                state,
                result != null && result.recipient() != null ? result.recipient() : user.getEmail(),
                result != null ? result.providerHost() : null,
                result != null ? result.messageId() : null,
                result != null ? result.providerResponse() : null,
                result != null ? result.diagnosticCode() : null,
                LocalDateTime.now(ZoneOffset.UTC)
        );
        return new AccountDeletionStatusResponse(
                true,
                user.getEmail(),
                saved.getStatus(),
                saved.getExpiresAt(),
                state,
                msg,
                diagnostics
        );
    }

    private EmailService.EmailDeliveryResult sendDeletionConfirmationEmail(User user, AccountDeletionRequest req, String code) {
        EmailTemplateService.EmailContent content = emailTemplateService.accountDeletionVerification(
                user.getFullName(),
                user.getEmail(),
                code,
                EXPIRY_MINUTES
        );
        EmailService.EmailDeliveryResult result = emailService.sendEmailWithOutcome(
                user.getEmail(),
                content,
                "account-delete-verify-" + req.getId() + "-" + System.nanoTime()
        );
        if (result == null || !result.delivered()) {
            String diag = result != null ? result.diagnosticCode() : "SMTP_ERROR";
            String host = result != null ? result.providerHost() : null;
            String providerResp = result != null ? result.providerResponse() : null;
            log.warn("flow='account-deletion-email' userId={} recipient='{}' status='FAILED' host='{}' diagnosticCode='{}' providerResponse='{}'",
                    user.getId(), user.getEmail(), host, diag, providerResp);
            String reason = (result != null && result.dryRun())
                    ? "Live email delivery is currently disabled on the server (APP_MAIL_ENABLED=false)."
                    : "We couldn't send your confirmation code. Please try again later.";
            throw new MailDeliveryException(reason);
        }
        log.info("flow='account-deletion-email' userId={} recipient='{}' status='{}' messageId='{}' response='{}'",
                user.getId(), user.getEmail(), result.state(), result.messageId(), result.providerResponse());

        EmailDeliveryEvent event = new EmailDeliveryEvent();
        event.setRecipientEmail(result.recipient() != null ? result.recipient() : user.getEmail());
        event.setSubject(content.subject());
        event.setProviderName(emailService.getProviderName() != null ? emailService.getProviderName() : "smtp");
        event.setProviderHost(result.providerHost());
        event.setProviderMessageId(result.messageId());
        event.setStatus(result.state() != null ? result.state() : EmailDeliveryState.ACCEPTED_BY_PROVIDER);
        event.setDiagnosticCode(result.diagnosticCode());
        event.setDiagnosticMessage(result.message());
        event.setProviderResponse(result.providerResponse());
        event.setLastEventAt(LocalDateTime.now(ZoneOffset.UTC));
        emailDeliveryEventRepository.save(event);

        return result;
    }

    private static String formatDeliveryStatusMessage(String state, String host, String email) {
        return switch (state) {
            case "DELIVERED" -> "Confirmation email delivered to " + email + ".";
            case "BOUNCED" -> "Confirmation email to " + email + " bounced. Please verify your email or try resending.";
            case "DEFERRED" -> "Confirmation email to " + email + " was temporarily deferred by the recipient mail server.";
            case "FAILED" -> "Unable to deliver confirmation email to " + email + ". Please try resending.";
            default -> "Accepted by mail provider (" + host + ") for " + email
                    + ". Final inbox delivery can take time and depends on your mail system (also check Spam/All Mail).";
        };
    }

    private static void deleteFileSafely(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(Path.of(filePath));
        } catch (Exception ex) {
            log.warn("Could not delete stored candidate file during account deletion: {}", ex.getMessage());
        }
    }

    private static String generateSixDigitCode() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    private static String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
