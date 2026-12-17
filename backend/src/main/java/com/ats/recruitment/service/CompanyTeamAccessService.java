package com.ats.recruitment.service;

import com.ats.recruitment.dto.request.AcceptInvitationRequest;
import com.ats.recruitment.dto.request.InviteCompanyMemberRequest;
import com.ats.recruitment.dto.request.UpdateCompanyMemberRoleRequest;
import com.ats.recruitment.dto.request.UpdateCompanyMemberStatusRequest;
import com.ats.recruitment.dto.response.AuthResponse;
import com.ats.recruitment.dto.response.UserSummary;
import com.ats.recruitment.dto.response.CompanyTeamAccessResponse;
import com.ats.recruitment.dto.response.CompanyTeamAccessResponse.CompanyInvitationItem;
import com.ats.recruitment.dto.response.CompanyTeamAccessResponse.CompanyTeamMemberItem;
import com.ats.recruitment.dto.response.CompanyTeamAccessResponse.TeamAuditLogItem;
import com.ats.recruitment.dto.response.InvitationDetailsResponse;
import com.ats.recruitment.entity.AuditLog;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.CompanyInvitation;
import com.ats.recruitment.entity.Interviewer;
import com.ats.recruitment.entity.InvitationStatus;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ConflictException;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.AuditLogRepository;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.CompanyInvitationRepository;
import com.ats.recruitment.repository.InterviewerRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Company-scoped team access, role-based access control (RBAC), and invitation management
 * restricted to {@code COMPANY_ADMIN} users within their own company.
 */
@Service
public class CompanyTeamAccessService {

    private static final Set<Role> ASSIGNABLE_COMPANY_ROLES = Set.of(
            Role.COMPANY_ADMIN,
            Role.RECRUITER,
            Role.INTERVIEWER
    );

    private static final List<String> TEAM_AUDIT_ACTIONS = List.of(
            "COMPANY_MEMBER_INVITED",
            "COMPANY_INVITATION_RESENT",
            "COMPANY_INVITATION_REVOKED",
            "COMPANY_INVITATION_ACCEPTED",
            "COMPANY_MEMBER_ROLE_CHANGED",
            "COMPANY_MEMBER_STATUS_CHANGED",
            "COMPANY_RECRUITER_CREATED"
    );

    private final CompanyAdminRepository companyAdminRepository;
    private final RecruiterRepository recruiterRepository;
    private final InterviewerRepository interviewerRepository;
    private final CompanyInvitationRepository invitationRepository;
    private final JobRepository jobRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final AuditLogService auditLogService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;

    public CompanyTeamAccessService(
            CompanyAdminRepository companyAdminRepository,
            RecruiterRepository recruiterRepository,
            InterviewerRepository interviewerRepository,
            CompanyInvitationRepository invitationRepository,
            JobRepository jobRepository,
            UserRepository userRepository,
            AuditLogRepository auditLogRepository,
            AuditLogService auditLogService,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            EmailService emailService,
            EmailTemplateService emailTemplateService
    ) {
        this.companyAdminRepository = companyAdminRepository;
        this.recruiterRepository = recruiterRepository;
        this.interviewerRepository = interviewerRepository;
        this.invitationRepository = invitationRepository;
        this.jobRepository = jobRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.auditLogService = auditLogService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.emailService = emailService;
        this.emailTemplateService = emailTemplateService;
    }

    @Transactional(readOnly = true)
    public CompanyTeamAccessResponse getTeamAccess(AuthenticatedUser currentUser) {
        Company company = requireOwnedCompany(currentUser);
        return buildTeamAccessResponse(company);
    }

    @Transactional
    public CompanyInvitationItem inviteMember(InviteCompanyMemberRequest request, AuthenticatedUser currentUser) {
        Company company = requireOwnedCompany(currentUser);
        if (!company.isActive()) {
            throw new BadRequestException("Suspended companies cannot invite new team members.");
        }

        Role targetRole = validateAssignableRole(request.role());
        String normalizedEmail = AuthService.normalizeEmail(request.email());

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists.");
        }

        invitationRepository.findFirstByCompanyIdAndEmailIgnoreCaseAndStatus(
                company.getId(), normalizedEmail, InvitationStatus.PENDING
        ).ifPresent(existing -> {
            if (existing.getExpiresAt().isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
                throw new ConflictException("A pending invitation already exists for " + normalizedEmail + ".");
            }
            existing.setStatus(InvitationStatus.EXPIRED);
            invitationRepository.save(existing);
        });

        User actor = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Acting admin account not found."));

        CompanyInvitation invitation = new CompanyInvitation();
        invitation.setCompany(company);
        invitation.setEmail(normalizedEmail);
        invitation.setFullName(trimToNull(request.fullName()));
        invitation.setRole(targetRole);
        invitation.setStatus(InvitationStatus.PENDING);
        invitation.setToken(UUID.randomUUID().toString());
        invitation.setInvitedBy(actor);
        invitation.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusDays(7));

        CompanyInvitation saved = invitationRepository.save(invitation);
        sendInvitationEmail(saved);
        auditLogService.record(
                currentUser,
                "COMPANY_MEMBER_INVITED",
                "COMPANY_INVITATION",
                saved.getId(),
                "Invited " + normalizedEmail + " as " + targetRole.name() + " to '" + company.getName() + "'"
        );

        return toInvitationItem(saved);
    }

    @Transactional
    public CompanyInvitationItem resendInvitation(Long invitationId, AuthenticatedUser currentUser) {
        Company company = requireOwnedCompany(currentUser);
        CompanyInvitation invitation = invitationRepository.findByIdAndCompanyId(invitationId, company.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found for your company."));

        if (invitation.getStatus() == InvitationStatus.ACCEPTED) {
            throw new BadRequestException("Accepted invitations cannot be resent.");
        }
        if (invitation.getStatus() == InvitationStatus.REVOKED) {
            throw new BadRequestException("Revoked invitations cannot be resent. Send a new invitation instead.");
        }

        invitation.setStatus(InvitationStatus.PENDING);
        invitation.setToken(UUID.randomUUID().toString());
        invitation.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusDays(7));
        CompanyInvitation saved = invitationRepository.save(invitation);
        sendInvitationEmail(saved);

        auditLogService.record(
                currentUser,
                "COMPANY_INVITATION_RESENT",
                "COMPANY_INVITATION",
                saved.getId(),
                "Resent " + saved.getRole().name() + " invitation to " + saved.getEmail()
        );

        return toInvitationItem(saved);
    }

    @Transactional
    public CompanyInvitationItem revokeInvitation(Long invitationId, AuthenticatedUser currentUser) {
        Company company = requireOwnedCompany(currentUser);
        CompanyInvitation invitation = invitationRepository.findByIdAndCompanyId(invitationId, company.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found for your company."));

        if (invitation.getStatus() == InvitationStatus.ACCEPTED) {
            throw new BadRequestException("Accepted invitations cannot be revoked.");
        }
        if (invitation.getStatus() == InvitationStatus.REVOKED) {
            throw new BadRequestException("Invitation is already revoked.");
        }

        invitation.setStatus(InvitationStatus.REVOKED);
        invitation.setRevokedAt(LocalDateTime.now(ZoneOffset.UTC));
        CompanyInvitation saved = invitationRepository.save(invitation);
        sendInvitationEmail(saved);

        auditLogService.record(
                currentUser,
                "COMPANY_INVITATION_REVOKED",
                "COMPANY_INVITATION",
                saved.getId(),
                "Revoked " + saved.getRole().name() + " invitation for " + saved.getEmail()
        );

        return toInvitationItem(saved);
    }

    @Transactional
    public CompanyTeamMemberItem updateMemberRole(
            Long userId,
            UpdateCompanyMemberRoleRequest request,
            AuthenticatedUser currentUser
    ) {
        Company company = requireOwnedCompany(currentUser);
        Role newRole = validateAssignableRole(request.role());
        User targetUser = requireCompanyMember(userId, company.getId());

        Role previousRole = targetUser.getRole();
        if (previousRole == newRole) {
            return toMemberItem(targetUser, company.getId());
        }

        if (previousRole == Role.COMPANY_ADMIN && targetUser.isActive() && newRole != Role.COMPANY_ADMIN) {
            ensureNotLastActiveCompanyAdmin(company.getId(), targetUser.getId(),
                    "Cannot change the role of the last active Company Admin.");
        }

        targetUser.setRole(newRole);
        User savedUser = userRepository.save(targetUser);
        ensureRoleProfileForCompany(savedUser, newRole, company);

        auditLogService.record(
                currentUser,
                "COMPANY_MEMBER_ROLE_CHANGED",
                "USER",
                savedUser.getId(),
                "Changed role for " + savedUser.getEmail() + " from " + previousRole.name() + " to " + newRole.name()
        );

        return toMemberItem(savedUser, company.getId());
    }

    @Transactional
    public CompanyTeamMemberItem updateMemberStatus(
            Long userId,
            UpdateCompanyMemberStatusRequest request,
            AuthenticatedUser currentUser
    ) {
        Company company = requireOwnedCompany(currentUser);
        User targetUser = requireCompanyMember(userId, company.getId());
        boolean nextActive = Boolean.TRUE.equals(request.active());

        if (targetUser.isActive() == nextActive) {
            return toMemberItem(targetUser, company.getId());
        }

        if (!nextActive && targetUser.getRole() == Role.COMPANY_ADMIN) {
            ensureNotLastActiveCompanyAdmin(company.getId(), targetUser.getId(),
                    "Cannot deactivate the last active Company Admin.");
        }

        targetUser.setActive(nextActive);
        User savedUser = userRepository.save(targetUser);

        auditLogService.record(
                currentUser,
                "COMPANY_MEMBER_STATUS_CHANGED",
                "USER",
                savedUser.getId(),
                (nextActive ? "Reactivated " : "Deactivated ") + savedUser.getEmail() + " (" + savedUser.getRole().name() + ")"
        );

        return toMemberItem(savedUser, company.getId());
    }

    @Transactional(readOnly = true)
    public InvitationDetailsResponse getInvitationDetails(String token) {
        CompanyInvitation invitation = invitationRepository.findByToken(token.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found."));
        InvitationStatus effectiveStatus = effectiveStatus(invitation);
        return new InvitationDetailsResponse(
                invitation.getCompany().getName(),
                invitation.getEmail(),
                invitation.getFullName(),
                invitation.getRole(),
                effectiveStatus,
                invitation.getExpiresAt()
        );
    }

    @Transactional
    public AuthResponse acceptInvitation(String token, AcceptInvitationRequest request) {
        CompanyInvitation invitation = invitationRepository.findByToken(token.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found."));
        InvitationStatus effectiveStatus = effectiveStatus(invitation);
        if (effectiveStatus == InvitationStatus.REVOKED) {
            throw new BadRequestException("This invitation has been revoked by the company administrator.");
        }
        if (effectiveStatus == InvitationStatus.ACCEPTED) {
            throw new BadRequestException("This invitation has already been accepted.");
        }
        if (effectiveStatus == InvitationStatus.EXPIRED) {
            invitation.setStatus(InvitationStatus.EXPIRED);
            invitationRepository.save(invitation);
            throw new BadRequestException("This invitation has expired. Ask your Company Admin to resend it.");
        }
        if (userRepository.existsByEmailIgnoreCase(invitation.getEmail())) {
            throw new ConflictException("An account with this email already exists.");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(invitation.getEmail());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(invitation.getRole());
        user.setActive(true);
        User savedUser = userRepository.save(user);

        ensureRoleProfileForCompany(savedUser, invitation.getRole(), invitation.getCompany());

        invitation.setStatus(InvitationStatus.ACCEPTED);
        invitation.setAcceptedAt(LocalDateTime.now(ZoneOffset.UTC));
        invitationRepository.save(invitation);

        auditLogService.record(
                savedUser,
                "COMPANY_INVITATION_ACCEPTED",
                "COMPANY_INVITATION",
                invitation.getId(),
                savedUser.getEmail() + " accepted " + invitation.getRole().name()
                        + " invitation for '" + invitation.getCompany().getName() + "'"
        );

        String jwt = jwtService.generateToken(savedUser);
        return AuthResponse.bearer(jwt, jwtService.getExpirationMs(), UserSummary.from(savedUser));
    }

    private Company requireOwnedCompany(AuthenticatedUser currentUser) {
        if (currentUser == null || currentUser.getRole() != Role.COMPANY_ADMIN) {
            throw new ForbiddenException("Only Company Admins can manage company team access.");
        }
        CompanyAdmin admin = companyAdminRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new ForbiddenException("No company profile is linked to this Company Admin account."));
        return admin.getCompany();
    }

    private Role validateAssignableRole(Role role) {
        if (role == null || !ASSIGNABLE_COMPANY_ROLES.contains(role)) {
            throw new BadRequestException("Allowed company roles are COMPANY_ADMIN, RECRUITER, and INTERVIEWER.");
        }
        return role;
    }

    private User requireCompanyMember(Long userId, Long companyId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Team member account not found."));
        if (!ASSIGNABLE_COMPANY_ROLES.contains(user.getRole())) {
            throw new ForbiddenException("You do not have permission to manage this account role.");
        }
        boolean belongsToCompany = companyAdminRepository.findByUserId(userId)
                .map(ca -> ca.getCompany().getId().equals(companyId))
                .orElse(false)
                || recruiterRepository.findByUserId(userId)
                .map(r -> r.getCompany().getId().equals(companyId))
                .orElse(false)
                || interviewerRepository.findByUserId(userId)
                .map(i -> i.getCompany() != null && i.getCompany().getId().equals(companyId))
                .orElse(false);

        if (!belongsToCompany) {
            throw new ForbiddenException("You do not have permission to manage users outside your company.");
        }
        return user;
    }

    private void ensureNotLastActiveCompanyAdmin(Long companyId, Long excludingUserId, String message) {
        long otherActiveAdmins = companyAdminRepository.findAllByCompanyId(companyId).stream()
                .map(CompanyAdmin::getUser)
                .filter(u -> !u.getId().equals(excludingUserId))
                .filter(u -> u.isActive() && u.getRole() == Role.COMPANY_ADMIN)
                .count();
        if (otherActiveAdmins == 0) {
            throw new BadRequestException(message);
        }
    }

    private void ensureRoleProfileForCompany(User user, Role role, Company company) {
        switch (role) {
            case COMPANY_ADMIN -> {
                if (companyAdminRepository.findByUserId(user.getId()).isEmpty()) {
                    CompanyAdmin admin = new CompanyAdmin();
                    admin.setUser(user);
                    admin.setCompany(company);
                    companyAdminRepository.save(admin);
                }
            }
            case RECRUITER -> {
                if (recruiterRepository.findByUserId(user.getId()).isEmpty()) {
                    Recruiter recruiter = new Recruiter();
                    recruiter.setUser(user);
                    recruiter.setCompany(company);
                    recruiterRepository.save(recruiter);
                }
            }
            case INTERVIEWER -> {
                Interviewer interviewer = interviewerRepository.findByUserId(user.getId())
                        .orElseGet(() -> {
                            Interviewer created = new Interviewer();
                            created.setUser(user);
                            return created;
                        });
                if (interviewer.getCompany() == null) {
                    interviewer.setCompany(company);
                }
                interviewerRepository.save(interviewer);
            }
            default -> throw new BadRequestException("Unsupported company role: " + role);
        }
    }

    private CompanyTeamAccessResponse buildTeamAccessResponse(Company company) {
        Map<Long, User> memberUsers = new LinkedHashMap<>();
        companyAdminRepository.findAllByCompanyId(company.getId())
                .forEach(ca -> memberUsers.put(ca.getUser().getId(), ca.getUser()));
        recruiterRepository.findAllByCompanyIdOrderByUserFullNameAsc(company.getId())
                .forEach(r -> memberUsers.putIfAbsent(r.getUser().getId(), r.getUser()));
        interviewerRepository.findAllByCompanyId(company.getId())
                .forEach(i -> memberUsers.putIfAbsent(i.getUser().getId(), i.getUser()));

        List<Job> jobs = jobRepository.findAllByCompanyIdOrderByCreatedAtDesc(company.getId());
        Map<Long, Long> assignedCounts = new LinkedHashMap<>();
        for (Job job : jobs) {
            if (job.getRecruiter() != null && job.getRecruiter().getUser() != null) {
                Long recruiterUserId = job.getRecruiter().getUser().getId();
                assignedCounts.merge(recruiterUserId, 1L, Long::sum);
            }
        }

        List<CompanyTeamMemberItem> members = memberUsers.values().stream()
                .filter(u -> ASSIGNABLE_COMPANY_ROLES.contains(u.getRole()))
                .sorted(Comparator.comparing(User::getFullName, String.CASE_INSENSITIVE_ORDER))
                .map(u -> new CompanyTeamMemberItem(
                        u.getId(),
                        u.getFullName(),
                        u.getEmail(),
                        u.getRole(),
                        u.isActive(),
                        u.isActive() ? "ACTIVE" : "DEACTIVATED",
                        "ACCEPTED",
                        assignedCounts.getOrDefault(u.getId(), 0L),
                        u.getCreatedAt()
                ))
                .toList();

        List<CompanyInvitation> rawInvitations = invitationRepository.findAllByCompanyIdOrderByCreatedAtDesc(company.getId());
        List<CompanyInvitationItem> invitations = rawInvitations.stream()
                .map(this::toInvitationItem)
                .toList();

        Set<Long> companyUserIds = memberUsers.keySet();
        Set<Long> companyInvitationIds = rawInvitations.stream()
                .map(CompanyInvitation::getId)
                .collect(java.util.stream.Collectors.toSet());

        List<TeamAuditLogItem> auditLogs = auditLogRepository
                .findTop100ByActionInOrderByCreatedAtDescIdDesc(TEAM_AUDIT_ACTIONS)
                .stream()
                .filter(log -> isAuditLogForCompany(log, companyUserIds, companyInvitationIds))
                .limit(25)
                .map(log -> new TeamAuditLogItem(
                        log.getId(),
                        log.getAction(),
                        log.getActorEmail(),
                        log.getActorRole(),
                        log.getSummary(),
                        log.getCreatedAt()
                ))
                .toList();

        return new CompanyTeamAccessResponse(
                company.getId(),
                company.getName(),
                members,
                invitations,
                auditLogs
        );
    }

    private boolean isAuditLogForCompany(AuditLog log, Set<Long> companyUserIds, Set<Long> companyInvitationIds) {
        if (log.getActorUser() != null && companyUserIds.contains(log.getActorUser().getId())) {
            return true;
        }
        if ("USER".equalsIgnoreCase(log.getEntityType()) && log.getEntityId() != null) {
            return companyUserIds.contains(log.getEntityId());
        }
        if ("COMPANY_INVITATION".equalsIgnoreCase(log.getEntityType()) && log.getEntityId() != null) {
            return companyInvitationIds.contains(log.getEntityId());
        }
        return false;
    }

    private CompanyTeamMemberItem toMemberItem(User user, Long companyId) {
        long assignedCount = jobRepository.findAllByCompanyIdOrderByCreatedAtDesc(companyId).stream()
                .filter(j -> j.getRecruiter() != null
                        && j.getRecruiter().getUser() != null
                        && j.getRecruiter().getUser().getId().equals(user.getId()))
                .count();
        return new CompanyTeamMemberItem(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.isActive() ? "ACTIVE" : "DEACTIVATED",
                "ACCEPTED",
                assignedCount,
                user.getCreatedAt()
        );
    }

    private CompanyInvitationItem toInvitationItem(CompanyInvitation inv) {
        return new CompanyInvitationItem(
                inv.getId(),
                inv.getEmail(),
                inv.getFullName(),
                inv.getRole(),
                effectiveStatus(inv),
                inv.getToken(),
                inv.getInvitedBy() != null ? inv.getInvitedBy().getFullName() : "Company Admin",
                inv.getExpiresAt(),
                inv.getCreatedAt()
        );
    }

    private InvitationStatus effectiveStatus(CompanyInvitation inv) {
        if (inv.getStatus() == InvitationStatus.PENDING
                && inv.getExpiresAt() != null
                && inv.getExpiresAt().isBefore(LocalDateTime.now(ZoneOffset.UTC))) {
            return InvitationStatus.EXPIRED;
        }
        return inv.getStatus();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void sendInvitationEmail(CompanyInvitation invitation) {
        try {
            String acceptUrl = emailService.getFrontendBaseUrl()
                    + "/accept-invitation?token=" + invitation.getToken();
            var content = emailTemplateService.teamInvitation(
                    invitation.getCompany().getName(),
                    invitation.getFullName(),
                    invitation.getRole().name(),
                    acceptUrl,
                    invitation.getExpiresAt().toLocalDate().toString()
            );
            emailService.sendEmailAsync(
                    invitation.getEmail(),
                    content,
                    "invite-" + invitation.getId() + "-" + invitation.getToken()
            );
        } catch (Exception ignored) {
            // Email failure must never roll back invitation creation/resend
        }
    }
}
