package com.ats.recruitment.service;

import com.ats.recruitment.dto.request.LoginRequest;
import com.ats.recruitment.dto.request.RegisterRequest;
import com.ats.recruitment.dto.response.AuthResponse;
import com.ats.recruitment.dto.response.UserSummary;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.ConflictException;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Handles candidate self-registration, email/password authentication, and current user lookup.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final CandidateRepository candidateRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;
    private final AuditLogService auditLogService;

    public AuthService(
            UserRepository userRepository,
            CandidateRepository candidateRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            EmailService emailService,
            EmailTemplateService emailTemplateService,
            AuditLogService auditLogService
    ) {
        this.userRepository = userRepository;
        this.candidateRepository = candidateRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.emailService = emailService;
        this.emailTemplateService = emailTemplateService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.role() != null && !request.role().isBlank()
                && !Role.CANDIDATE.name().equalsIgnoreCase(request.role().trim())) {
            throw new ForbiddenException(
                    "Public registration is restricted to candidate accounts. Privileged roles cannot be self-assigned."
            );
        }

        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists.");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.CANDIDATE);
        user.setActive(true);
        User savedUser = userRepository.save(user);

        Candidate candidate = new Candidate();
        candidate.setUser(savedUser);
        candidate.setYearsOfExperience(0);
        candidateRepository.save(candidate);

        String token = jwtService.generateToken(savedUser);
        WelcomeEmailOutcome outcome = sendCandidateWelcomeEmail(savedUser);
        return AuthResponse.bearer(
                token,
                jwtService.getExpirationMs(),
                UserSummary.from(savedUser),
                outcome.status(),
                outcome.message()
        );
    }

    @Transactional
    public WelcomeEmailOutcome resendWelcomeEmail(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        return sendCandidateWelcomeEmail(user);
    }

    public record WelcomeEmailOutcome(String status, String message) {
    }

    private WelcomeEmailOutcome sendCandidateWelcomeEmail(User user) {
        String email = user.getEmail() != null ? user.getEmail().trim() : "";
        if (email.isBlank() || !email.contains("@")) {
            auditLogService.record(
                    user,
                    "CANDIDATE_WELCOME_EMAIL_SKIPPED",
                    "USER",
                    user.getId(),
                    "Skipped welcome email: no valid email on file."
            );
            return new WelcomeEmailOutcome("SKIPPED_NO_EMAIL", "Account created, but no valid email address is on file.");
        }
        try {
            EmailService.EmailDeliveryResult result = emailService.sendEmailWithOutcome(
                    email,
                    emailTemplateService.candidateWelcome(
                            user.getFullName(),
                            email,
                            emailService.getFrontendBaseUrl() + "/login"
                    ),
                    "candidate-welcome-" + user.getId()
            );
            if (result != null && result.delivered()) {
                String status = "DEDUPLICATED".equals(result.diagnosticCode()) ? "SMTP_ACCEPTED" : "SMTP_ACCEPTED";
                auditLogService.record(
                        user,
                        "CANDIDATE_WELCOME_EMAIL_SENT",
                        "USER",
                        user.getId(),
                        "Welcome email accepted by SMTP for userId=" + user.getId()
                );
                return new WelcomeEmailOutcome(
                        status,
                        "Welcome email accepted for delivery to " + email + "."
                );
            }
            if (result != null && result.dryRun()) {
                auditLogService.record(
                        user,
                        "CANDIDATE_WELCOME_EMAIL_DRY_RUN",
                        "USER",
                        user.getId(),
                        "Welcome email dry-run for userId=" + user.getId()
                );
                return new WelcomeEmailOutcome(
                        "DRY_RUN",
                        "Account created (email delivery is in dry-run mode)."
                );
            }
            String diag = result != null ? result.diagnosticCode() : "SMTP_ERROR";
            auditLogService.record(
                    user,
                    "CANDIDATE_WELCOME_EMAIL_FAILED",
                    "USER",
                    user.getId(),
                    "Welcome email failed (" + diag + ") for userId=" + user.getId()
            );
            return new WelcomeEmailOutcome(
                    "FAILED",
                    "Account created, but we could not send the welcome email (" + diag + "). You can retry from your profile."
            );
        } catch (Exception ex) {
            auditLogService.record(
                    user,
                    "CANDIDATE_WELCOME_EMAIL_FAILED",
                    "USER",
                    user.getId(),
                    "Welcome email failed (" + ex.getClass().getSimpleName() + ") for userId=" + user.getId()
            );
            return new WelcomeEmailOutcome(
                    "FAILED",
                    "Account created, but welcome email delivery failed. You can retry later."
            );
        }
    }

    @Transactional
    public WelcomeEmailOutcome resendLoginEmail(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        if (user.getRole() != Role.CANDIDATE) {
            throw new ForbiddenException("Only candidate accounts receive candidate sign-in email notifications.");
        }
        return sendCandidateLoginEmail(user);
    }

    private WelcomeEmailOutcome sendCandidateLoginEmail(User user) {
        String email = user.getEmail() != null ? user.getEmail().trim() : "";
        if (email.isBlank() || !email.contains("@")) {
            auditLogService.record(
                    user,
                    "CANDIDATE_LOGIN_EMAIL_SKIPPED",
                    "USER",
                    user.getId(),
                    "Skipped sign-in notification email: no valid email on file."
            );
            return new WelcomeEmailOutcome("SKIPPED_NO_EMAIL", "Signed in, but no verified email address is on file.");
        }
        String signInTimeText = ZonedDateTime.now(ZoneId.of("Asia/Kolkata"))
                .format(DateTimeFormatter.ofPattern("dd-MM-yyyy hh:mm a 'IST'", Locale.ENGLISH));
        long minuteBucket = System.currentTimeMillis() / 60_000L;
        try {
            EmailService.EmailDeliveryResult result = emailService.sendEmailWithOutcome(
                    email,
                    emailTemplateService.candidateLoginNotification(
                            user.getFullName(),
                            email,
                            signInTimeText,
                            emailService.getFrontendBaseUrl() + "/candidate"
                    ),
                    "candidate-login-" + user.getId() + "-" + minuteBucket
            );
            if (result != null && result.delivered()) {
                auditLogService.record(
                        user,
                        "CANDIDATE_LOGIN_EMAIL_SENT",
                        "USER",
                        user.getId(),
                        "Sign-in notification email accepted by SMTP for userId=" + user.getId()
                );
                return new WelcomeEmailOutcome(
                        "SMTP_ACCEPTED",
                        "Sign-in notification accepted for delivery to " + email + "."
                );
            }
            if (result != null && result.dryRun()) {
                auditLogService.record(
                        user,
                        "CANDIDATE_LOGIN_EMAIL_DRY_RUN",
                        "USER",
                        user.getId(),
                        "Sign-in notification dry-run for userId=" + user.getId()
                );
                return new WelcomeEmailOutcome(
                        "DRY_RUN",
                        "Signed in (email delivery is in dry-run mode)."
                );
            }
            String diag = result != null ? result.diagnosticCode() : "SMTP_ERROR";
            auditLogService.record(
                    user,
                    "CANDIDATE_LOGIN_EMAIL_FAILED",
                    "USER",
                    user.getId(),
                    "Sign-in notification email failed (" + diag + ") for userId=" + user.getId()
            );
            return new WelcomeEmailOutcome(
                    "FAILED",
                    "Signed in, but we could not send the login notification email (" + diag + ")."
            );
        } catch (Exception ex) {
            auditLogService.record(
                    user,
                    "CANDIDATE_LOGIN_EMAIL_FAILED",
                    "USER",
                    user.getId(),
                    "Sign-in notification email failed (" + ex.getClass().getSimpleName() + ") for userId=" + user.getId()
            );
            return new WelcomeEmailOutcome(
                    "FAILED",
                    "Signed in, but login notification email delivery failed."
            );
        }
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String identifier = request.resolvedIdentifier();
        User user = userRepository.findByEmailIgnoreCase(identifier)
                .or(() -> userRepository.findByUsernameIgnoreCase(identifier))
                .orElseThrow(() -> {
                    log.warn("Login failed: no account found for identifier='{}'", identifier);
                    return new BadCredentialsException("Invalid email or password.");
                });

        String passwordHash = user.getPasswordHash();
        if (passwordHash == null || passwordHash.isBlank()
                || !passwordEncoder.matches(request.password(), passwordHash)) {
            log.warn("Login failed: invalid password for userId={} role={}", user.getId(), user.getRole());
            throw new BadCredentialsException("Invalid email or password.");
        }

        if (!user.isActive()) {
            log.warn("Login blocked: deactivated account userId={} role={}", user.getId(), user.getRole());
            throw new DisabledException("Account is deactivated. Please contact an administrator.");
        }

        String token = jwtService.generateToken(user);
        log.info("Login succeeded for userId={} role={}", user.getId(), user.getRole());
        if (user.getRole() == Role.CANDIDATE) {
            WelcomeEmailOutcome outcome = sendCandidateLoginEmail(user);
            return AuthResponse.bearer(
                    token,
                    jwtService.getExpirationMs(),
                    UserSummary.from(user),
                    outcome.status(),
                    outcome.message()
            );
        }
        return AuthResponse.bearer(token, jwtService.getExpirationMs(), UserSummary.from(user));
    }

    @Transactional(readOnly = true)
    public UserSummary getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        return UserSummary.from(user);
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
