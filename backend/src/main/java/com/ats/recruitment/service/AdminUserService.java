package com.ats.recruitment.service;

import com.ats.recruitment.dto.request.AdminCreateUserRequest;
import com.ats.recruitment.dto.request.UpdateUserRoleRequest;
import com.ats.recruitment.dto.response.AdminUserDetailResponse;
import com.ats.recruitment.dto.response.CompanySummary;
import com.ats.recruitment.dto.response.PageResponse;
import com.ats.recruitment.dto.response.RecruiterOption;
import com.ats.recruitment.dto.response.UserSummary;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.Interviewer;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ConflictException;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.InterviewerRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Super Admin / Platform Admin operations for searching users, provisioning accounts
 * (including Company Admins & Recruiters), managing roles/status with last-admin protection,
 * and recording audit logs.
 */
@Service
public class AdminUserService {

    private static final List<Role> PLATFORM_ADMIN_ROLES = List.of(Role.SUPER_ADMIN, Role.ADMIN);

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CandidateRepository candidateRepository;
    private final RecruiterRepository recruiterRepository;
    private final CompanyAdminRepository companyAdminRepository;
    private final InterviewerRepository interviewerRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    public AdminUserService(
            UserRepository userRepository,
            CompanyRepository companyRepository,
            CandidateRepository candidateRepository,
            RecruiterRepository recruiterRepository,
            CompanyAdminRepository companyAdminRepository,
            InterviewerRepository interviewerRepository,
            PasswordEncoder passwordEncoder,
            AuditLogService auditLogService
    ) {
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.candidateRepository = candidateRepository;
        this.recruiterRepository = recruiterRepository;
        this.companyAdminRepository = companyAdminRepository;
        this.interviewerRepository = interviewerRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<UserSummary> listUsers(Role roleFilter) {
        return userRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(user -> roleFilter == null || user.getRole() == roleFilter)
                .map(UserSummary::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<UserSummary> searchUsers(
            Role roleFilter,
            Boolean activeFilter,
            String query,
            int page,
            int size
    ) {
        String qNorm = query == null ? null : trimToNull(query.toLowerCase(Locale.ROOT));
        List<UserSummary> filtered = userRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(user -> roleFilter == null || user.getRole() == roleFilter)
                .filter(user -> activeFilter == null || user.isActive() == activeFilter)
                .filter(user -> qNorm == null
                        || user.getFullName().toLowerCase(Locale.ROOT).contains(qNorm)
                        || (user.getUsername() != null && user.getUsername().toLowerCase(Locale.ROOT).contains(qNorm))
                        || user.getEmail().toLowerCase(Locale.ROOT).contains(qNorm))
                .map(UserSummary::from)
                .toList();
        return PageResponse.of(filtered, page, size);
    }

    @Transactional(readOnly = true)
    public AdminUserDetailResponse getUserDetail(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        Recruiter recruiter = recruiterRepository.findByUserId(userId).orElse(null);
        CompanyAdmin companyAdmin = companyAdminRepository.findByUserId(userId).orElse(null);
        Candidate candidate = candidateRepository.findByUserId(userId).orElse(null);
        return AdminUserDetailResponse.from(user, recruiter, companyAdmin, candidate);
    }

    @Transactional(readOnly = true)
    public List<CompanySummary> listCompanies() {
        return companyRepository.findAllByOrderByNameAsc().stream()
                .map(CompanySummary::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RecruiterOption> listRecruiters() {
        return recruiterRepository.findAll().stream()
                .map(RecruiterOption::from)
                .toList();
    }

    @Transactional
    public UserSummary createUser(AdminCreateUserRequest request, AuthenticatedUser currentUser) {
        if (request.role() == Role.SUPER_ADMIN && currentUser.getRole() != Role.SUPER_ADMIN) {
            throw new ForbiddenException("Only an authorized Super Admin can provision a Super Admin account.");
        }
        String normalizedEmail = AuthService.normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists.");
        }

        boolean requiresCompany = request.role() == Role.RECRUITER || request.role() == Role.COMPANY_ADMIN;
        Company resolvedCompany = requiresCompany
                ? resolveCompanyForOrgUser(
                        request.role(),
                        request.companyId(),
                        request.companyName(),
                        request.companyIndustry(),
                        request.companyLocation(),
                        request.companyWebsite()
                )
                : null;

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setActive(true);
        User savedUser = userRepository.save(user);

        if (request.role() == Role.CANDIDATE) {
            Candidate candidate = new Candidate();
            candidate.setUser(savedUser);
            candidate.setPhone(trimToNull(request.phone()));
            candidate.setYearsOfExperience(0);
            candidateRepository.save(candidate);
        } else if (request.role() == Role.RECRUITER) {
            Recruiter recruiter = new Recruiter();
            recruiter.setUser(savedUser);
            recruiter.setCompany(resolvedCompany);
            recruiter.setJobTitle(trimToNull(request.jobTitle()));
            recruiter.setDepartment(trimToNull(request.department()));
            recruiter.setPhone(trimToNull(request.phone()));
            recruiterRepository.save(recruiter);
        } else if (request.role() == Role.COMPANY_ADMIN) {
            CompanyAdmin companyAdmin = new CompanyAdmin();
            companyAdmin.setUser(savedUser);
            companyAdmin.setCompany(resolvedCompany);
            companyAdmin.setJobTitle(trimToNull(request.jobTitle()));
            companyAdmin.setPhone(trimToNull(request.phone()));
            companyAdminRepository.save(companyAdmin);
        } else if (request.role() == Role.INTERVIEWER) {
            Interviewer interviewer = new Interviewer();
            interviewer.setUser(savedUser);
            interviewer.setDesignation(trimToNull(request.jobTitle()));
            interviewer.setDepartment(trimToNull(request.department()));
            interviewer.setPhone(trimToNull(request.phone()));
            interviewer.setYearsOfExperience(0);
            interviewerRepository.save(interviewer);
        }

        auditLogService.record(
                currentUser,
                "USER_CREATED",
                "USER",
                savedUser.getId(),
                "Provisioned " + savedUser.getRole().name() + " account for " + savedUser.getEmail()
        );

        return UserSummary.from(savedUser);
    }

    @Transactional
    public UserSummary updateUserStatus(Long targetUserId, Long actingAdminId, boolean active) {
        if (targetUserId.equals(actingAdminId) && !active) {
            throw new BadRequestException("You cannot deactivate your own administrator account.");
        }

        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        if (user.getRole() == Role.SUPER_ADMIN) {
            User actor = userRepository.findById(actingAdminId).orElse(null);
            if (actor == null || actor.getRole() != Role.SUPER_ADMIN) {
                throw new ForbiddenException("Only an authorized Super Admin can modify a Super Admin account.");
            }
        }

        if (!active && user.getRole().isPlatformAdmin() && user.isActive()
                && userRepository.countByRoleInAndActiveTrue(PLATFORM_ADMIN_ROLES) <= 1) {
            throw new BadRequestException("Cannot deactivate the last active platform administrator account.");
        }

        boolean changed = user.isActive() != active;
        user.setActive(active);
        User saved = userRepository.save(user);

        if (changed) {
            User actor = userRepository.findById(actingAdminId).orElse(null);
            auditLogService.record(
                    actor,
                    "USER_STATUS_CHANGED",
                    "USER",
                    saved.getId(),
                    "Updated account status for " + saved.getEmail() + " to " + (active ? "ACTIVE" : "DEACTIVATED")
            );
        }
        return UserSummary.from(saved);
    }

    @Transactional
    public UserSummary updateUserRole(
            Long targetUserId,
            Long actingAdminId,
            UpdateUserRoleRequest request
    ) {
        if (targetUserId.equals(actingAdminId)) {
            throw new BadRequestException("You cannot modify your own administrator role.");
        }

        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        Role previousRole = user.getRole();
        Role targetRole = request.role();
        if (previousRole == Role.SUPER_ADMIN || targetRole == Role.SUPER_ADMIN) {
            User actor = userRepository.findById(actingAdminId).orElse(null);
            if (actor == null || actor.getRole() != Role.SUPER_ADMIN) {
                throw new ForbiddenException("Only an authorized Super Admin can assign or revoke Super Admin privileges.");
            }
        }

        if (previousRole.isPlatformAdmin() && user.isActive() && !targetRole.isPlatformAdmin()
                && userRepository.countByRoleInAndActiveTrue(PLATFORM_ADMIN_ROLES) <= 1) {
            throw new BadRequestException("Cannot remove platform admin role from the last active administrator.");
        }

        if (targetRole == Role.CANDIDATE && candidateRepository.findByUserId(user.getId()).isEmpty()) {
            Candidate candidate = new Candidate();
            candidate.setUser(user);
            candidate.setYearsOfExperience(0);
            candidateRepository.save(candidate);
        } else if (targetRole == Role.RECRUITER && recruiterRepository.findByUserId(user.getId()).isEmpty()) {
            Company company = resolveCompanyForOrgUser(
                    targetRole, request.companyId(), request.companyName(), null, null, null
            );
            Recruiter recruiter = new Recruiter();
            recruiter.setUser(user);
            recruiter.setCompany(company);
            recruiter.setJobTitle(trimToNull(request.jobTitle()));
            recruiter.setDepartment(trimToNull(request.department()));
            recruiterRepository.save(recruiter);
        } else if (targetRole == Role.COMPANY_ADMIN && companyAdminRepository.findByUserId(user.getId()).isEmpty()) {
            Company company = resolveCompanyForOrgUser(
                    targetRole, request.companyId(), request.companyName(), null, null, null
            );
            CompanyAdmin companyAdmin = new CompanyAdmin();
            companyAdmin.setUser(user);
            companyAdmin.setCompany(company);
            companyAdmin.setJobTitle(trimToNull(request.jobTitle()));
            companyAdminRepository.save(companyAdmin);
        }

        if (previousRole == targetRole) {
            return UserSummary.from(user);
        }

        user.setRole(targetRole);
        User saved = userRepository.save(user);

        User actor = userRepository.findById(actingAdminId).orElse(null);
        auditLogService.record(
                actor,
                "USER_ROLE_CHANGED",
                "USER",
                saved.getId(),
                "Changed role for " + saved.getEmail() + " from " + previousRole.name() + " to " + targetRole.name()
        );

        return UserSummary.from(saved);
    }

    private Company resolveCompanyForOrgUser(
            Role role,
            Long companyId,
            String rawCompanyName,
            String companyIndustry,
            String companyLocation,
            String companyWebsite
    ) {
        if (companyId != null) {
            return companyRepository.findById(companyId)
                    .orElseThrow(() -> new ResourceNotFoundException("Selected company was not found."));
        }
        String companyName = trimToNull(rawCompanyName);
        if (companyName == null) {
            throw new BadRequestException(
                    role.name() + " accounts require either an existing companyId or a companyName."
            );
        }

        return companyRepository.findByNameIgnoreCase(companyName)
                .orElseGet(() -> {
                    Company company = new Company();
                    company.setName(companyName);
                    company.setIndustry(trimToNull(companyIndustry));
                    company.setLocation(trimToNull(companyLocation));
                    company.setWebsite(trimToNull(companyWebsite));
                    company.setApprovalStatus(CompanyApprovalStatus.APPROVED);
                    company.setActive(true);
                    return companyRepository.save(company);
                });
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
