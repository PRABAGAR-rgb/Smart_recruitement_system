package com.ats.recruitment.service;

import com.ats.recruitment.dto.request.RequestEmailChangeRequest;
import com.ats.recruitment.dto.request.VerifyEmailChangeRequest;
import com.ats.recruitment.dto.response.AuthResponse;
import com.ats.recruitment.dto.response.EmailChangeStatusResponse;
import com.ats.recruitment.dto.response.UserSummary;
import com.ats.recruitment.entity.EmailChangeRequest;
import com.ats.recruitment.entity.EmailChangeStatus;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ConflictException;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.exception.MailDeliveryException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.exception.TooManyRequestsException;
import com.ats.recruitment.repository.EmailChangeRequestRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.JwtService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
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
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles secure, verified email changes for authenticated {@code CANDIDATE} users.
 */
@Service
public class EmailChangeService {

    private static final int EXPIRY_MINUTES = 15;
    private static final int RATE_LIMIT_MAX_ATTEMPTS = 5;
    private static final Duration RATE_LIMIT_WINDOW = Duration.ofMinutes(10);
    private static final SecureRandom RANDOM = new SecureRandom();
    private final Map<Long, Deque<Instant>> requestTimestampsByUser = new ConcurrentHashMap<>();

    private final UserRepository userRepository;
    private final EmailChangeRequestRepository requestRepository;
    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;
    private final AuditLogService auditLogService;
    private final JwtService jwtService;

    public EmailChangeService(
            UserRepository userRepository,
            EmailChangeRequestRepository requestRepository,
            EmailService emailService,
            EmailTemplateService emailTemplateService,
            AuditLogService auditLogService,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.requestRepository = requestRepository;
        this.emailService = emailService;
        this.emailTemplateService = emailTemplateService;
        this.auditLogService = auditLogService;
        this.jwtService = jwtService;
    }

    @Transactional
    public EmailChangeStatusResponse getStatus(Long userId) {
        User user = requireCandidateUser(userId);
        var pendingOpt = requestRepository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, EmailChangeStatus.PENDING);
        if (pendingOpt.isEmpty()) {
            return new EmailChangeStatusResponse(false, user.getEmail(), null, null, null);
        }
        EmailChangeRequest pending = pendingOpt.get();
        if (pending.getExpiresAt().isBefore(LocalDateTime.now(ZoneOffset.UTC))) {
            pending.setStatus(EmailChangeStatus.EXPIRED);
            requestRepository.save(pending);
            return new EmailChangeStatusResponse(false, user.getEmail(), null, EmailChangeStatus.EXPIRED, null);
        }
        return new EmailChangeStatusResponse(
                true,
                user.getEmail(),
                pending.getNewEmail(),
                pending.getStatus(),
                pending.getExpiresAt()
        );
    }

    @Transactional
    public EmailChangeStatusResponse requestEmailChange(Long userId, RequestEmailChangeRequest request) {
        User user = requireCandidateUser(userId);
        String normalizedNew = AuthService.normalizeEmail(request.newEmail());
        if (normalizedNew.equalsIgnoreCase(user.getEmail())) {
            throw new BadRequestException("New email must be different from your current account email.");
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedNew)) {
            throw new ConflictException("An account with this email address already exists.");
        }
        enforceRateLimit(userId);

        requestRepository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, EmailChangeStatus.PENDING)
                .ifPresent(existing -> {
                    existing.setStatus(EmailChangeStatus.CANCELLED);
                    existing.setCancelledAt(LocalDateTime.now(ZoneOffset.UTC));
                    requestRepository.save(existing);
                });

        String code = generateSixDigitCode();
        EmailChangeRequest entity = new EmailChangeRequest();
        entity.setUser(user);
        entity.setOldEmail(user.getEmail());
        entity.setNewEmail(normalizedNew);
        entity.setCodeHash(sha256(code));
        entity.setStatus(EmailChangeStatus.PENDING);
        entity.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(EXPIRY_MINUTES));
        EmailChangeRequest saved = requestRepository.save(entity);

        sendVerificationCodeEmail(user, saved, code);
        auditLogService.record(
                user,
                "CANDIDATE_EMAIL_CHANGE_REQUESTED",
                "USER",
                user.getId(),
                "Candidate requested email change verification to " + normalizedNew
        );

        return new EmailChangeStatusResponse(
                true,
                user.getEmail(),
                saved.getNewEmail(),
                saved.getStatus(),
                saved.getExpiresAt()
        );
    }

    @Transactional
    public EmailChangeStatusResponse resendVerification(Long userId) {
        User user = requireCandidateUser(userId);
        EmailChangeRequest pending = requestRepository
                .findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, EmailChangeStatus.PENDING)
                .orElseThrow(() -> new BadRequestException("No pending email change request found."));

        if (userRepository.existsByEmailIgnoreCase(pending.getNewEmail())) {
            throw new ConflictException("That email address is now in use by another account.");
        }
        enforceRateLimit(userId);

        String code = generateSixDigitCode();
        pending.setCodeHash(sha256(code));
        pending.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(EXPIRY_MINUTES));
        EmailChangeRequest saved = requestRepository.save(pending);

        sendVerificationCodeEmail(user, saved, code);
        return new EmailChangeStatusResponse(
                true,
                user.getEmail(),
                saved.getNewEmail(),
                saved.getStatus(),
                saved.getExpiresAt()
        );
    }

    @Transactional
    public EmailChangeStatusResponse cancelEmailChange(Long userId) {
        User user = requireCandidateUser(userId);
        EmailChangeRequest pending = requestRepository
                .findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, EmailChangeStatus.PENDING)
                .orElseThrow(() -> new BadRequestException("No pending email change request to cancel."));

        pending.setStatus(EmailChangeStatus.CANCELLED);
        pending.setCancelledAt(LocalDateTime.now(ZoneOffset.UTC));
        requestRepository.save(pending);

        auditLogService.record(
                user,
                "CANDIDATE_EMAIL_CHANGE_CANCELLED",
                "USER",
                user.getId(),
                "Candidate cancelled pending email change to " + pending.getNewEmail()
        );

        return new EmailChangeStatusResponse(false, user.getEmail(), null, EmailChangeStatus.CANCELLED, null);
    }

    @Transactional
    public AuthResponse verifyEmailChange(Long userId, VerifyEmailChangeRequest request) {
        User user = requireCandidateUser(userId);
        EmailChangeRequest pending = requestRepository
                .findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, EmailChangeStatus.PENDING)
                .orElseThrow(() -> new BadRequestException("No pending email change request found."));

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (pending.getExpiresAt().isBefore(now)) {
            pending.setStatus(EmailChangeStatus.EXPIRED);
            requestRepository.save(pending);
            throw new BadRequestException("Verification code has expired. Request a new verification code.");
        }

        String submittedHash = sha256(request.code().trim());
        if (!MessageDigest.isEqual(
                submittedHash.getBytes(StandardCharsets.UTF_8),
                pending.getCodeHash().getBytes(StandardCharsets.UTF_8)
        )) {
            throw new BadRequestException("Invalid verification code. Please check your email and try again.");
        }

        if (userRepository.existsByEmailIgnoreCase(pending.getNewEmail())) {
            throw new ConflictException("That email address is already associated with another account.");
        }

        String oldEmail = user.getEmail();
        user.setEmail(pending.getNewEmail());
        User savedUser = userRepository.save(user);

        pending.setStatus(EmailChangeStatus.VERIFIED);
        pending.setVerifiedAt(now);
        requestRepository.save(pending);

        auditLogService.record(
                savedUser,
                "CANDIDATE_EMAIL_CHANGED",
                "USER",
                savedUser.getId(),
                "Candidate verified and changed email from " + oldEmail + " to " + savedUser.getEmail()
        );

        try {
            emailService.sendEmailAsync(
                    oldEmail,
                    emailTemplateService.emailChangeCompletedNotice(
                            savedUser.getFullName(),
                            oldEmail,
                            savedUser.getEmail(),
                            emailService.getFrontendBaseUrl() + "/candidate/profile"
                    ),
                    "email-changed-notice-" + pending.getId()
            );
        } catch (Exception ignored) {
            // Never roll back verified email change if old-address notice fails
        }

        String newToken = jwtService.generateToken(savedUser);
        return AuthResponse.bearer(newToken, jwtService.getExpirationMs(), UserSummary.from(savedUser));
    }

    private User requireCandidateUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        if (user.getRole() != Role.CANDIDATE) {
            throw new ForbiddenException("Only authenticated candidates can manage candidate email changes.");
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
                        "Too many verification code requests. Please wait a few minutes before trying again."
                );
            }
            timestamps.addLast(now);
        }
    }

    private void sendVerificationCodeEmail(User user, EmailChangeRequest req, String code) {
        EmailService.EmailDeliveryResult result = emailService.sendEmailWithOutcome(
                req.getNewEmail(),
                emailTemplateService.emailChangeVerification(
                        user.getFullName(),
                        req.getNewEmail(),
                        code,
                        EXPIRY_MINUTES
                ),
                "email-verify-" + req.getId() + "-" + System.nanoTime()
        );
        if (result == null || !result.delivered()) {
            String reason = (result != null && result.dryRun())
                    ? "Live email delivery is currently disabled on the server (APP_MAIL_ENABLED=false)."
                    : "Unable to deliver the verification code email right now ("
                            + (result != null ? result.diagnosticCode() : "SMTP_ERROR")
                            + "). Please try again.";
            throw new MailDeliveryException(reason);
        }
    }

    private static String generateSixDigitCode() {
        int n = RANDOM.nextInt(1_000_000);
        return String.format("%06d", n);
    }

    static String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
