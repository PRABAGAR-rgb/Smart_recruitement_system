package com.ats.recruitment.service;

import com.ats.recruitment.dto.request.AssignJobRecruiterRequest;
import com.ats.recruitment.dto.request.CompanyInviteRecruiterRequest;
import com.ats.recruitment.dto.request.UpdateCompanyProfileRequest;
import com.ats.recruitment.dto.response.CompanyAdminOverviewResponse;
import com.ats.recruitment.dto.response.CompanyGovernanceResponse;
import com.ats.recruitment.dto.response.JobResponse;
import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.ApplicationStatusHistory;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ConflictException;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.ApplicationStatusHistoryRepository;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Single-company administration operations strictly scoped to the authenticated
 * {@code COMPANY_ADMIN}'s validated company on the server.
 */
@Service
public class CompanyAdminService {

    private final CompanyAdminRepository companyAdminRepository;
    private final CompanyRepository companyRepository;
    private final RecruiterRepository recruiterRepository;
    private final JobRepository jobRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository historyRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    public CompanyAdminService(
            CompanyAdminRepository companyAdminRepository,
            CompanyRepository companyRepository,
            RecruiterRepository recruiterRepository,
            JobRepository jobRepository,
            ApplicationRepository applicationRepository,
            ApplicationStatusHistoryRepository historyRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuditLogService auditLogService
    ) {
        this.companyAdminRepository = companyAdminRepository;
        this.companyRepository = companyRepository;
        this.recruiterRepository = recruiterRepository;
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public CompanyAdminOverviewResponse getCompanyOverview(AuthenticatedUser currentUser) {
        Company company = requireOwnedCompany(currentUser.getId());
        List<Recruiter> recruiters = recruiterRepository.findAllByCompanyIdOrderByUserFullNameAsc(company.getId());
        List<Job> jobs = jobRepository.findAllByCompanyIdOrderByCreatedAtDesc(company.getId());
        long openJobs = jobs.stream().filter(j -> j.getStatus() == JobStatus.OPEN).count();

        List<Long> jobIds = jobs.stream()
                .filter(java.util.Objects::nonNull)
                .map(job -> job.getId())
                .filter(java.util.Objects::nonNull)
                .toList();
        List<Application> apps = jobIds.isEmpty()
                ? List.of()
                : applicationRepository.findAllByJobIdInOrderByAppliedAtDesc(jobIds);

        long hiredCount = apps.stream().filter(a -> "HIRED".equalsIgnoreCase(a.getStatus())).count();
        BigDecimal avgMatch = null;
        if (!apps.isEmpty()) {
            BigDecimal totalMatch = BigDecimal.ZERO;
            for (Application app : apps) {
                BigDecimal matchPercentage = app.getMatchPercentage();
                if (matchPercentage != null) {
                    totalMatch = totalMatch.add(matchPercentage);
                }
            }
            avgMatch = totalMatch.divide(BigDecimal.valueOf(apps.size()), 1, RoundingMode.HALF_UP);
        }

        List<CompanyAdminOverviewResponse.CompanyRecruiterMemberResponse> members = recruiters.stream()
                .map(r -> {
                    long assignedCount = jobs.stream()
                            .filter(j -> j.getRecruiter() != null && j.getRecruiter().getId().equals(r.getId()))
                            .count();
                    return new CompanyAdminOverviewResponse.CompanyRecruiterMemberResponse(
                            r.getId(),
                            r.getUser().getId(),
                            r.getUser().getFullName(),
                            r.getUser().getEmail(),
                            r.getJobTitle(),
                            r.getDepartment(),
                            r.getPhone(),
                            r.getUser().isActive(),
                            assignedCount
                    );
                })
                .toList();

        List<ApplicationStatusHistory> allHistory = new ArrayList<>();
        for (Application app : apps) {
            allHistory.addAll(historyRepository.findAllByApplicationIdOrderByChangedAtAsc(app.getId()));
        }
        List<CompanyAdminOverviewResponse.CompanyActivityItem> recentActivity = allHistory.stream()
                .sorted(Comparator.comparing(
                        (ApplicationStatusHistory h) -> h.getChangedAt(),
                        Comparator.nullsLast(Comparator.naturalOrder())
                ).reversed())
                .limit(10)
                .map(h -> new CompanyAdminOverviewResponse.CompanyActivityItem(
                        h.getApplication().getId(),
                        h.getApplication().getJob().getId(),
                        h.getApplication().getJob().getTitle(),
                        h.getApplication().getCandidate().getUser().getFullName(),
                        h.getFromStatus(),
                        h.getToStatus(),
                        h.getChangedAt()
                ))
                .toList();

        return new CompanyAdminOverviewResponse(
                CompanyGovernanceResponse.from(company, recruiters.size(), jobs.size(), openJobs),
                recruiters.size(),
                jobs.size(),
                openJobs,
                apps.size(),
                hiredCount,
                avgMatch,
                members,
                recentActivity
        );
    }

    @Transactional(readOnly = true)
    public CompanyGovernanceResponse getCompanyProfile(AuthenticatedUser currentUser) {
        Company company = requireOwnedCompany(currentUser.getId());
        return CompanyGovernanceResponse.from(
                company,
                recruiterRepository.countByCompanyId(company.getId()),
                jobRepository.countByCompanyId(company.getId()),
                jobRepository.countByCompanyIdAndStatus(company.getId(), JobStatus.OPEN)
        );
    }

    @Transactional
    public CompanyGovernanceResponse updateCompanyProfile(
            UpdateCompanyProfileRequest request,
            AuthenticatedUser currentUser
    ) {
        Company company = requireOwnedCompany(currentUser.getId());
        String newName = request.name().trim();
        companyRepository.findByNameIgnoreCase(newName).ifPresent(existing -> {
            if (!existing.getId().equals(company.getId())) {
                throw new ConflictException("Another company already uses this name.");
            }
        });

        company.setName(newName);
        company.setIndustry(trimToNull(request.industry()));
        company.setWebsite(trimToNull(request.website()));
        company.setLocation(trimToNull(request.location()));
        company.setContactEmail(trimToNull(request.contactEmail()));
        company.setContactPhone(trimToNull(request.contactPhone()));
        company.setDescription(trimToNull(request.description()));
        company.setLogoUrl(trimToNull(request.logoUrl()));

        Company saved = companyRepository.save(company);
        auditLogService.record(
                currentUser,
                "COMPANY_PROFILE_UPDATED",
                "COMPANY",
                saved.getId(),
                "Company Admin updated profile for '" + saved.getName() + "'"
        );

        return CompanyGovernanceResponse.from(
                saved,
                recruiterRepository.countByCompanyId(saved.getId()),
                jobRepository.countByCompanyId(saved.getId()),
                jobRepository.countByCompanyIdAndStatus(saved.getId(), JobStatus.OPEN)
        );
    }

    @Transactional(readOnly = true)
    public List<CompanyAdminOverviewResponse.CompanyRecruiterMemberResponse> listCompanyRecruiters(
            AuthenticatedUser currentUser
    ) {
        Company company = requireOwnedCompany(currentUser.getId());
        List<Job> jobs = jobRepository.findAllByCompanyIdOrderByCreatedAtDesc(company.getId());
        return recruiterRepository.findAllByCompanyIdOrderByUserFullNameAsc(company.getId()).stream()
                .map(r -> new CompanyAdminOverviewResponse.CompanyRecruiterMemberResponse(
                        r.getId(),
                        r.getUser().getId(),
                        r.getUser().getFullName(),
                        r.getUser().getEmail(),
                        r.getJobTitle(),
                        r.getDepartment(),
                        r.getPhone(),
                        r.getUser().isActive(),
                        jobs.stream().filter(j -> j.getRecruiter() != null && j.getRecruiter().getId().equals(r.getId())).count()
                ))
                .toList();
    }

    @Transactional
    public CompanyAdminOverviewResponse.CompanyRecruiterMemberResponse inviteRecruiter(
            CompanyInviteRecruiterRequest request,
            AuthenticatedUser currentUser
    ) {
        Company company = requireOwnedCompany(currentUser.getId());
        if (!company.isActive()) {
            throw new BadRequestException("Suspended companies cannot create new recruiter accounts.");
        }

        String normalizedEmail = AuthService.normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists.");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.RECRUITER);
        user.setActive(true);
        User savedUser = userRepository.save(user);

        Recruiter recruiter = new Recruiter();
        recruiter.setUser(savedUser);
        recruiter.setCompany(company);
        recruiter.setJobTitle(trimToNull(request.jobTitle()));
        recruiter.setDepartment(trimToNull(request.department()));
        recruiter.setPhone(trimToNull(request.phone()));
        Recruiter savedRecruiter = recruiterRepository.save(recruiter);

        auditLogService.record(
                currentUser,
                "COMPANY_RECRUITER_CREATED",
                "USER",
                savedUser.getId(),
                "Company Admin invited RECRUITER " + savedUser.getEmail() + " to '" + company.getName() + "'"
        );

        return new CompanyAdminOverviewResponse.CompanyRecruiterMemberResponse(
                savedRecruiter.getId(),
                savedUser.getId(),
                savedUser.getFullName(),
                savedUser.getEmail(),
                savedRecruiter.getJobTitle(),
                savedRecruiter.getDepartment(),
                savedRecruiter.getPhone(),
                savedUser.isActive(),
                0L
        );
    }

    @Transactional
    public JobResponse assignRecruiterToJob(
            Long jobId,
            AssignJobRecruiterRequest request,
            AuthenticatedUser currentUser
    ) {
        Company company = requireOwnedCompany(currentUser.getId());
        Job job = jobRepository.findWithDetailsById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job opening not found."));
        if (!job.getCompany().getId().equals(company.getId())) {
            throw new ForbiddenException("You do not have permission to assign recruiters to another company's job.");
        }

        Recruiter recruiter = recruiterRepository.findById(request.recruiterId())
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter profile not found."));
        if (!recruiter.getCompany().getId().equals(company.getId())) {
            throw new ForbiddenException("Selected recruiter does not belong to your company.");
        }
        if (!recruiter.getUser().isActive()) {
            throw new BadRequestException("Cannot assign an inactive recruiter to a job.");
        }

        job.setRecruiter(recruiter);
        Job saved = jobRepository.save(job);
        auditLogService.record(
                currentUser,
                "JOB_RECRUITER_ASSIGNED",
                "JOB",
                saved.getId(),
                "Assigned recruiter " + recruiter.getUser().getEmail() + " to job '" + saved.getTitle() + "'"
        );
        return JobResponse.from(saved, applicationRepository.countByJobId(saved.getId()));
    }

    public Company requireOwnedCompany(Long userId) {
        CompanyAdmin admin = companyAdminRepository.findByUserId(userId)
                .orElseThrow(() -> new ForbiddenException("Company Admin organization mapping not found."));
        return admin.getCompany();
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
