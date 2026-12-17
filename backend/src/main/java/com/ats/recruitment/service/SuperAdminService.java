package com.ats.recruitment.service;

import com.ats.recruitment.dto.request.CompanyApprovalRequest;
import com.ats.recruitment.dto.request.CompanyRegistrationRequest;
import com.ats.recruitment.dto.request.ModerateJobRequest;
import com.ats.recruitment.dto.response.AuditLogResponse;
import com.ats.recruitment.dto.response.CompanyGovernanceResponse;
import com.ats.recruitment.dto.response.ModeratedJobResponse;
import com.ats.recruitment.dto.response.SuperAdminOverviewResponse;
import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobModerationStatus;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ConflictException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.AuditLogRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Platform-wide Super Admin operations: overview metrics, company registration review,
 * company suspension/reactivation, and job posting moderation.
 */
@Service
public class SuperAdminService {

    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final RecruiterRepository recruiterRepository;
    private final JobRepository jobRepository;
    private final ApplicationRepository applicationRepository;
    private final AuditLogRepository auditLogRepository;
    private final AuditLogService auditLogService;

    public SuperAdminService(
            CompanyRepository companyRepository,
            UserRepository userRepository,
            RecruiterRepository recruiterRepository,
            JobRepository jobRepository,
            ApplicationRepository applicationRepository,
            AuditLogRepository auditLogRepository,
            AuditLogService auditLogService
    ) {
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.recruiterRepository = recruiterRepository;
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.auditLogRepository = auditLogRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public SuperAdminOverviewResponse getPlatformOverview() {
        List<Company> companies = companyRepository.findAllByOrderByNameAsc();
        List<User> users = userRepository.findAllByOrderByCreatedAtDesc();
        List<Job> jobs = jobRepository.findAllByOrderByCreatedAtDesc();
        List<Application> applications = applicationRepository.findAll();

        long pendingCompanies = companies.stream().filter(c -> c.getApprovalStatus() == CompanyApprovalStatus.PENDING).count();
        long approvedCompanies = companies.stream().filter(c -> c.getApprovalStatus() == CompanyApprovalStatus.APPROVED).count();
        long rejectedCompanies = companies.stream().filter(c -> c.getApprovalStatus() == CompanyApprovalStatus.REJECTED).count();
        long suspendedCompanies = companies.stream().filter(c -> !c.isActive()).count();

        long activeUsers = users.stream().filter(User::isActive).count();
        long superAdmins = users.stream().filter(u -> u.getRole().isPlatformAdmin()).count();
        long companyAdmins = users.stream().filter(u -> u.getRole() == Role.COMPANY_ADMIN).count();
        long recruiters = users.stream().filter(u -> u.getRole() == Role.RECRUITER).count();
        long candidates = users.stream().filter(u -> u.getRole() == Role.CANDIDATE).count();

        long openJobs = jobs.stream().filter(j -> j.getStatus() == JobStatus.OPEN).count();
        long reportedJobs = jobs.stream().filter(Job::isReported).count();
        long hiddenJobs = jobs.stream().filter(j -> j.getModerationStatus() == JobModerationStatus.HIDDEN_BY_ADMIN).count();
        long hiredApps = applications.stream().filter(a -> "HIRED".equalsIgnoreCase(a.getStatus())).count();

        List<AuditLogResponse> recentAudit = auditLogRepository.findAllByOrderByCreatedAtDescIdDesc().stream()
                .limit(10)
                .map(AuditLogResponse::from)
                .toList();

        return new SuperAdminOverviewResponse(
                companies.size(),
                pendingCompanies,
                approvedCompanies,
                rejectedCompanies,
                suspendedCompanies,
                users.size(),
                activeUsers,
                superAdmins,
                companyAdmins,
                recruiters,
                candidates,
                jobs.size(),
                openJobs,
                reportedJobs,
                hiddenJobs,
                applications.size(),
                hiredApps,
                recentAudit
        );
    }

    @Transactional
    public CompanyGovernanceResponse submitCompanyRegistration(CompanyRegistrationRequest request) {
        String normalizedName = request.name().trim();
        if (companyRepository.findByNameIgnoreCase(normalizedName).isPresent()) {
            throw new ConflictException("A company registration with this name already exists.");
        }

        Company company = new Company();
        company.setName(normalizedName);
        company.setIndustry(trimToNull(request.industry()));
        company.setWebsite(trimToNull(request.website()));
        company.setLocation(trimToNull(request.location()));
        company.setContactEmail(request.contactEmail().trim().toLowerCase(Locale.ROOT));
        company.setContactPhone(trimToNull(request.contactPhone()));
        company.setDescription(trimToNull(request.description()));
        company.setApprovalStatus(CompanyApprovalStatus.PENDING);
        company.setActive(false);

        Company saved = companyRepository.save(company);
        auditLogService.record(
                (User) null,
                "COMPANY_REGISTRATION_SUBMITTED",
                "COMPANY",
                saved.getId(),
                "Company registration submitted for '" + saved.getName() + "' (PENDING)"
        );
        return CompanyGovernanceResponse.from(saved, 0L, 0L, 0L);
    }

    @Transactional(readOnly = true)
    public List<CompanyGovernanceResponse> listCompanies(
            CompanyApprovalStatus approvalStatus,
            Boolean active,
            String query
    ) {
        String qNorm = query == null ? null : trimToNull(query.toLowerCase(Locale.ROOT));
        return companyRepository.findAllByOrderByNameAsc().stream()
                .filter(c -> approvalStatus == null || c.getApprovalStatus() == approvalStatus)
                .filter(c -> active == null || c.isActive() == active)
                .filter(c -> qNorm == null
                        || contains(c.getName(), qNorm)
                        || contains(c.getIndustry(), qNorm)
                        || contains(c.getLocation(), qNorm)
                        || contains(c.getContactEmail(), qNorm))
                .map(c -> CompanyGovernanceResponse.from(
                        c,
                        recruiterRepository.countByCompanyId(c.getId()),
                        jobRepository.countByCompanyId(c.getId()),
                        jobRepository.countByCompanyIdAndStatus(c.getId(), JobStatus.OPEN)
                ))
                .toList();
    }

    @Transactional
    public CompanyGovernanceResponse createApprovedCompany(
            CompanyRegistrationRequest request,
            AuthenticatedUser currentUser
    ) {
        String normalizedName = request.name().trim();
        if (companyRepository.findByNameIgnoreCase(normalizedName).isPresent()) {
            throw new ConflictException("A company with this name already exists.");
        }

        User reviewer = userRepository.findById(currentUser.getId()).orElse(null);
        Company company = new Company();
        company.setName(normalizedName);
        company.setIndustry(trimToNull(request.industry()));
        company.setWebsite(trimToNull(request.website()));
        company.setLocation(trimToNull(request.location()));
        company.setContactEmail(request.contactEmail().trim().toLowerCase(Locale.ROOT));
        company.setContactPhone(trimToNull(request.contactPhone()));
        company.setDescription(trimToNull(request.description()));
        company.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        company.setActive(true);
        company.setReviewedByUser(reviewer);
        company.setReviewedAt(LocalDateTime.now());

        Company saved = companyRepository.save(company);
        auditLogService.record(
                reviewer,
                "COMPANY_CREATED",
                "COMPANY",
                saved.getId(),
                "Created and approved company '" + saved.getName() + "'"
        );
        return CompanyGovernanceResponse.from(saved, 0L, 0L, 0L);
    }

    @Transactional
    public CompanyGovernanceResponse reviewCompanyApproval(
            Long companyId,
            CompanyApprovalRequest request,
            AuthenticatedUser currentUser
    ) {
        if (request.approvalStatus() == CompanyApprovalStatus.PENDING) {
            throw new BadRequestException("Specify APPROVED or REJECTED to complete company review.");
        }
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found."));

        User reviewer = userRepository.findById(currentUser.getId()).orElse(null);
        CompanyApprovalStatus previous = company.getApprovalStatus();
        company.setApprovalStatus(request.approvalStatus());
        company.setModerationNote(trimToNull(request.note()));
        company.setReviewedByUser(reviewer);
        company.setReviewedAt(LocalDateTime.now());
        if (request.approvalStatus() == CompanyApprovalStatus.APPROVED) {
            company.setActive(true);
        }

        Company saved = companyRepository.save(company);
        auditLogService.record(
                reviewer,
                "COMPANY_APPROVAL_UPDATED",
                "COMPANY",
                saved.getId(),
                "Company '" + saved.getName() + "' review: " + previous.name() + " -> " + saved.getApprovalStatus().name()
        );

        return CompanyGovernanceResponse.from(
                saved,
                recruiterRepository.countByCompanyId(saved.getId()),
                jobRepository.countByCompanyId(saved.getId()),
                jobRepository.countByCompanyIdAndStatus(saved.getId(), JobStatus.OPEN)
        );
    }

    @Transactional
    public CompanyGovernanceResponse updateCompanyStatus(
            Long companyId,
            boolean active,
            String note,
            AuthenticatedUser currentUser
    ) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found."));

        User actor = userRepository.findById(currentUser.getId()).orElse(null);
        company.setActive(active);
        String cleanNote = trimToNull(note);
        if (cleanNote != null) {
            company.setModerationNote(cleanNote);
        }
        company.setReviewedByUser(actor);
        company.setReviewedAt(LocalDateTime.now());
        Company saved = companyRepository.save(company);

        auditLogService.record(
                actor,
                active ? "COMPANY_REACTIVATED" : "COMPANY_SUSPENDED",
                "COMPANY",
                saved.getId(),
                (active ? "Reactivated" : "Suspended") + " company '" + saved.getName() + "'"
        );

        return CompanyGovernanceResponse.from(
                saved,
                recruiterRepository.countByCompanyId(saved.getId()),
                jobRepository.countByCompanyId(saved.getId()),
                jobRepository.countByCompanyIdAndStatus(saved.getId(), JobStatus.OPEN)
        );
    }

    @Transactional(readOnly = true)
    public List<ModeratedJobResponse> listJobsForModeration(
            JobModerationStatus moderationStatus,
            Boolean reportedOnly,
            String query
    ) {
        String qNorm = query == null ? null : trimToNull(query.toLowerCase(Locale.ROOT));
        return jobRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(j -> moderationStatus == null || j.getModerationStatus() == moderationStatus)
                .filter(j -> !Boolean.TRUE.equals(reportedOnly) || j.isReported())
                .filter(j -> qNorm == null
                        || contains(j.getTitle(), qNorm)
                        || contains(j.getCompany().getName(), qNorm)
                        || (j.getRecruiter() != null && contains(j.getRecruiter().getUser().getFullName(), qNorm)))
                .map(j -> ModeratedJobResponse.from(j, applicationRepository.countByJobId(j.getId())))
                .toList();
    }

    @Transactional
    public ModeratedJobResponse moderateJob(
            Long jobId,
            ModerateJobRequest request,
            AuthenticatedUser currentUser
    ) {
        Job job = jobRepository.findWithDetailsById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job opening not found."));

        job.setModerationStatus(request.moderationStatus());
        job.setModerationNote(trimToNull(request.moderationNote()));
        if (request.moderationStatus() == JobModerationStatus.CLEAR) {
            job.setReported(false);
        }
        Job saved = jobRepository.save(job);

        auditLogService.record(
                currentUser,
                "JOB_MODERATED",
                "JOB",
                saved.getId(),
                "Moderated job '" + saved.getTitle() + "' -> " + saved.getModerationStatus().name()
        );
        return ModeratedJobResponse.from(saved, applicationRepository.countByJobId(saved.getId()));
    }

    private static boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
