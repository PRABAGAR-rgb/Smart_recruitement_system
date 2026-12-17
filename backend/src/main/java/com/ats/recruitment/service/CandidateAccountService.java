package com.ats.recruitment.service;

import com.ats.recruitment.dto.request.ChangePasswordRequest;
import com.ats.recruitment.dto.request.NotificationPreferencesRequest;
import com.ats.recruitment.dto.response.NotificationPreferencesResponse;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages authenticated candidate password updates and notification preferences.
 */
@Service
public class CandidateAccountService {

    private final UserRepository userRepository;
    private final CandidateRepository candidateRepository;
    private final ResumeService resumeService;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    public CandidateAccountService(
            UserRepository userRepository,
            CandidateRepository candidateRepository,
            ResumeService resumeService,
            PasswordEncoder passwordEncoder,
            AuditLogService auditLogService
    ) {
        this.userRepository = userRepository;
        this.candidateRepository = candidateRepository;
        this.resumeService = resumeService;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect.");
        }
        if (request.confirmPassword() != null && !request.confirmPassword().isBlank()
                && !request.newPassword().equals(request.confirmPassword())) {
            throw new BadRequestException("New password and confirmation do not match.");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BadRequestException("New password must be different from your current password.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);

        auditLogService.record(
                user,
                "CANDIDATE_PASSWORD_CHANGED",
                "USER",
                user.getId(),
                "Candidate changed account password"
        );
    }

    @Transactional
    public NotificationPreferencesResponse getPreferences(Long userId) {
        Candidate candidate = resumeService.findOrCreateCandidate(userId);
        return NotificationPreferencesResponse.from(candidate);
    }

    @Transactional
    public NotificationPreferencesResponse updatePreferences(
            Long userId,
            NotificationPreferencesRequest request
    ) {
        Candidate candidate = resumeService.findOrCreateCandidate(userId);
        candidate.setNotifyApplicationUpdates(request.notifyApplicationUpdates());
        candidate.setNotifyInterviewInvites(request.notifyInterviewInvites());
        candidate.setNotifyRecruiterMessages(request.notifyRecruiterMessages());
        return NotificationPreferencesResponse.from(candidateRepository.save(candidate));
    }
}
