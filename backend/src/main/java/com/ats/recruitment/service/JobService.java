package com.ats.recruitment.service;

import com.ats.recruitment.dto.request.CompanyJobPayload;
import com.ats.recruitment.dto.request.CreateJobRequest;
import com.ats.recruitment.dto.request.JobApprovalActionRequest;
import com.ats.recruitment.dto.request.JobUpsertRequest;
import com.ats.recruitment.dto.request.UpdateJobRequest;
import com.ats.recruitment.dto.response.CompanyAdminJobDashboardResponse;
import com.ats.recruitment.dto.response.CompanyJobPageResponse;
import com.ats.recruitment.dto.response.CompanySummary;
import com.ats.recruitment.dto.response.InterviewerOption;
import com.ats.recruitment.dto.response.JobApplicationCountResponse;
import com.ats.recruitment.dto.response.JobResponse;
import com.ats.recruitment.dto.response.ManageTeamOptionsResponse;
import com.ats.recruitment.dto.response.RecruiterOption;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobApprovalHistory;
import com.ats.recruitment.entity.JobModerationStatus;
import com.ats.recruitment.entity.JobSkill;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.NotificationType;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.SalaryPeriod;
import com.ats.recruitment.entity.Skill;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.entity.WorkMode;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.JobApprovalHistoryRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.SkillRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Manages job openings, skill associations, public job discovery, and lifecycle transitions.
 */
@Service
public class JobService {

    private static final ObjectMapper LIST_CODEC = new ObjectMapper();

    private final JobRepository jobRepository;
    private final RecruiterRepository recruiterRepository;
    private final CompanyAdminRepository companyAdminRepository;
    private final SkillRepository skillRepository;
    private final ApplicationRepository applicationRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final JobApprovalHistoryRepository approvalHistoryRepository;
    private final NotificationService notificationService;
    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;

    public JobService(
            JobRepository jobRepository,
            RecruiterRepository recruiterRepository,
            CompanyAdminRepository companyAdminRepository,
            SkillRepository skillRepository,
            ApplicationRepository applicationRepository,
            UserRepository userRepository,
            AuditLogService auditLogService,
            JobApprovalHistoryRepository approvalHistoryRepository,
            NotificationService notificationService,
            EmailService emailService,
            EmailTemplateService emailTemplateService
    ) {
        this.jobRepository = jobRepository;
        this.recruiterRepository = recruiterRepository;
        this.companyAdminRepository = companyAdminRepository;
        this.skillRepository = skillRepository;
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.approvalHistoryRepository = approvalHistoryRepository;
        this.notificationService = notificationService;
        this.emailService = emailService;
        this.emailTemplateService = emailTemplateService;
    }

    @Transactional(readOnly = true)
    public List<JobResponse> listPublishedJobs(
            String query,
            String location,
            String department,
            String employmentType,
            String workMode,
            Integer maxExperience,
            String skill
    ) {
        String qNorm = normalizeFilter(query);
        String locNorm = normalizeFilter(location);
        String deptNorm = normalizeFilter(department);
        String empNorm = normalizeFilter(employmentType);
        String modeNorm = normalizeFilter(workMode);
        String skillNorm = normalizeFilter(skill);

        return jobRepository.findAllByStatusOrderByCreatedAtDesc(JobStatus.OPEN).stream()
                .filter(JobService::isPubliclyVisibleJob)
                .filter(job -> qNorm == null || matchesQuery(job, qNorm))
                .filter(job -> locNorm == null || containsIgnoreCase(job.getLocation(), locNorm))
                .filter(job -> deptNorm == null || containsIgnoreCase(job.getDepartment(), deptNorm))
                .filter(job -> empNorm == null || job.getEmploymentType().name().equalsIgnoreCase(empNorm))
                .filter(job -> modeNorm == null || job.getWorkMode().name().equalsIgnoreCase(modeNorm))
                .filter(job -> maxExperience == null || job.getMinExperience() <= maxExperience)
                .filter(job -> skillNorm == null || hasMatchingSkill(job, skillNorm))
                .map(job -> JobResponse.from(job, 0L))
                .toList();
    }

    @Transactional(readOnly = true)
    public JobResponse getPublishedJob(Long jobId) {
        Job job = jobRepository.findWithDetailsById(jobId)
                .filter(j -> j.getStatus() == JobStatus.OPEN && isPubliclyVisibleJob(j))
                .orElseThrow(() -> new ResourceNotFoundException("Published job opening not found."));
        return JobResponse.from(job, 0L);
    }

    @Transactional
    public void reportPublicJob(Long jobId, String reason, AuthenticatedUser currentUser) {
        Job job = jobRepository.findWithDetailsById(jobId)
                .filter(j -> j.getStatus() == JobStatus.OPEN && isPubliclyVisibleJob(j))
                .orElseThrow(() -> new ResourceNotFoundException("Published job opening not found."));

        String trimmedReason = reason == null ? "" : reason.trim();
        if (trimmedReason.length() < 5) {
            throw new BadRequestException("Please provide a brief reason (at least 5 characters) to report this job.");
        }

        job.setReported(true);
        job.setReportReason(trimmedReason);
        job.setReportedAt(LocalDateTime.now());
        if (job.getModerationStatus() == JobModerationStatus.CLEAR) {
            job.setModerationStatus(JobModerationStatus.FLAGGED);
        }
        Job saved = jobRepository.save(job);
        auditLogService.record(
                currentUser,
                "JOB_REPORTED",
                "JOB",
                saved.getId(),
                "Reported job '" + saved.getTitle() + "' for moderation review"
        );
    }

    @Transactional(readOnly = true)
    public List<Job> listAuthorizedJobEntities(AuthenticatedUser currentUser) {
        if (currentUser.getRole().isPlatformAdmin()) {
            return jobRepository.findAllByOrderByCreatedAtDesc();
        }
        if (currentUser.getRole() == Role.COMPANY_ADMIN) {
            Company company = requireOwnedCompany(currentUser.getId());
            return jobRepository.findAllByCompanyIdOrderByCreatedAtDesc(company.getId());
        }
        Recruiter recruiter = recruiterRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter profile not found."));
        return jobRepository.findAllByRecruiterIdOrderByCreatedAtDesc(recruiter.getId());
    }

    @Transactional(readOnly = true)
    public List<Job> listApplicationAuthorizedJobEntities(AuthenticatedUser currentUser) {
        if (currentUser.getRole().isPlatformAdmin() || currentUser.getRole() == Role.COMPANY_ADMIN) {
            return listAuthorizedJobEntities(currentUser);
        }
        Recruiter recruiter = recruiterRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter profile not found."));
        return jobRepository.findAllByCompanyIdOrderByCreatedAtDesc(recruiter.getCompany().getId()).stream()
                .filter(job -> isRecruiterAssignedToJob(job, recruiter.getId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<JobResponse> listManagedJobs(
            AuthenticatedUser currentUser,
            JobStatus statusFilter,
            String query
    ) {
        return listManagedJobs(currentUser, statusFilter, query, null, null, null);
    }

    @Transactional(readOnly = true)
    public List<JobResponse> listManagedJobs(
            AuthenticatedUser currentUser,
            JobStatus statusFilter,
            String query,
            String departmentFilter,
            EmploymentType employmentTypeFilter,
            WorkMode workModeFilter
    ) {
        List<Job> jobs = listAuthorizedJobEntities(currentUser);

        String qNorm = normalizeFilter(query);
        String deptNorm = normalizeFilter(departmentFilter);
        return jobs.stream()
                .filter(job -> statusFilter == null || job.getStatus() == statusFilter)
                .filter(job -> deptNorm == null || containsIgnoreCase(job.getDepartment(), deptNorm))
                .filter(job -> employmentTypeFilter == null || job.getEmploymentType() == employmentTypeFilter)
                .filter(job -> workModeFilter == null || job.getWorkMode() == workModeFilter)
                .filter(job -> qNorm == null || matchesCompanyJobSearch(job, qNorm))
                .map(job -> toJobResponseWithHistory(job, applicationRepository.countByJobId(job.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public JobResponse getManagedJob(Long jobId, AuthenticatedUser currentUser) {
        Job job = findAuthorizedJob(jobId, currentUser);
        return toJobResponseWithHistory(job, applicationRepository.countByJobId(job.getId()));
    }

    @Transactional(readOnly = true)
    public ManageTeamOptionsResponse getManagedTeamOptions(AuthenticatedUser currentUser) {
        Long companyId = null;
        String companyName = null;
        if (currentUser.getRole() == Role.RECRUITER) {
            Recruiter caller = recruiterRepository.findByUserId(currentUser.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Recruiter profile not found."));
            companyId = caller.getCompany().getId();
            companyName = caller.getCompany().getName();
        } else if (currentUser.getRole() == Role.COMPANY_ADMIN) {
            Company company = requireOwnedCompany(currentUser.getId());
            companyId = company.getId();
            companyName = company.getName();
        }

        final Long scopedCompanyId = companyId;
        List<RecruiterOption> recruiters = (scopedCompanyId != null
                ? recruiterRepository.findAllByCompanyIdOrderByUserFullNameAsc(scopedCompanyId)
                : recruiterRepository.findAll())
                .stream()
                .filter(r -> r.getUser().isActive())
                .map(RecruiterOption::from)
                .toList();

        List<InterviewerOption> interviewers = userRepository
                .findAllByRoleInAndActiveTrueOrderByFullNameAsc(
                        List.of(Role.INTERVIEWER, Role.RECRUITER, Role.COMPANY_ADMIN, Role.SUPER_ADMIN, Role.ADMIN)
                )
                .stream()
                .filter(u -> u.getRole() != Role.RECRUITER || scopedCompanyId == null
                        || recruiterRepository.findByUserId(u.getId())
                                .map(r -> r.getCompany().getId().equals(scopedCompanyId))
                                .orElse(false))
                .map(InterviewerOption::from)
                .toList();

        return new ManageTeamOptionsResponse(companyName, recruiters, interviewers);
    }

    @Transactional
    public JobResponse createJob(JobUpsertRequest request, AuthenticatedUser currentUser) {
        validateManagedJobPayload(request);

        Recruiter recruiter = resolveOwnerRecruiter(request, currentUser);
        assertCompanyOperational(recruiter.getCompany());
        boolean publish = Boolean.TRUE.equals(request.publishImmediately());
        boolean submitApproval = Boolean.TRUE.equals(request.submitForApproval());
        if (publish && request.applicationDeadline() != null
                && request.applicationDeadline().isBefore(LocalDate.now())) {
            throw new BadRequestException("Closing date cannot be in the past for a published job.");
        }

        User actor = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        Job job = new Job();
        job.setRecruiter(recruiter);
        job.setCompany(recruiter.getCompany());
        applyFields(job, request);
        if (publish) {
            assertPublishableFieldsPresent(job);
            job.setStatus(JobStatus.OPEN);
            job.setPublishedAt(LocalDateTime.now());
        } else if (submitApproval) {
            assertPublishableFieldsPresent(job);
            job.setStatus(JobStatus.PENDING_APPROVAL);
            job.setPublishedAt(null);
            job.setSubmittedForApprovalAt(LocalDateTime.now(java.time.ZoneOffset.UTC));
            job.setSubmittedByUser(actor);
        } else {
            job.setStatus(JobStatus.DRAFT);
            job.setPublishedAt(null);
        }

        Job saved = jobRepository.save(job);
        if (submitApproval) {
            recordApprovalHistory(saved, "SUBMITTED_FOR_APPROVAL", null, JobStatus.PENDING_APPROVAL, null, actor);
            notifyCompanyAdminsOfSubmission(saved, actor);
        }
        auditLogService.record(
                currentUser,
                "JOB_CREATED",
                "JOB",
                saved.getId(),
                "Created job opening '" + saved.getTitle() + "' (" + saved.getStatus().name() + ")"
        );
        return toJobResponseWithHistory(saved, 0L);
    }

    @Transactional
    public JobResponse updateJob(Long jobId, JobUpsertRequest request, AuthenticatedUser currentUser) {
        Job job = findAuthorizedJob(jobId, currentUser);
        if (job.getStatus() == JobStatus.ARCHIVED) {
            throw new BadRequestException("Archived jobs cannot be edited.");
        }
        validateManagedJobPayload(request);
        if (job.getStatus() == JobStatus.OPEN
                && request.applicationDeadline() != null
                && request.applicationDeadline().isBefore(LocalDate.now())) {
            throw new BadRequestException("Closing date cannot be in the past for an open job.");
        }

        applyFields(job, request);

        User actor = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        JobStatus previousStatus = job.getStatus();
        boolean submittedNow = false;

        if (Boolean.TRUE.equals(request.publishImmediately()) && job.getStatus() != JobStatus.OPEN) {
            if (currentUser.getRole() == Role.RECRUITER
                    && (job.getStatus() == JobStatus.PENDING_APPROVAL || job.getStatus() == JobStatus.CHANGES_REQUESTED)) {
                throw new ForbiddenException("Only a Company Admin can approve and publish this job opening.");
            }
            if (job.getModerationStatus() == JobModerationStatus.HIDDEN_BY_ADMIN) {
                throw new BadRequestException("This job has been hidden by a platform administrator and cannot be published.");
            }
            assertCompanyOperational(job.getCompany());
            if (job.getApplicationDeadline() != null && job.getApplicationDeadline().isBefore(LocalDate.now())) {
                throw new BadRequestException("Update the closing date before publishing this job.");
            }
            assertPublishableFieldsPresent(job);
            job.setStatus(JobStatus.OPEN);
            if (job.getPublishedAt() == null) {
                job.setPublishedAt(LocalDateTime.now());
            }
        } else if (Boolean.TRUE.equals(request.submitForApproval())) {
            if (job.getStatus() == JobStatus.PENDING_APPROVAL) {
                throw new BadRequestException("This job opening is already pending Company Admin approval.");
            }
            if (job.getStatus() == JobStatus.DRAFT
                    || job.getStatus() == JobStatus.CHANGES_REQUESTED
                    || job.getStatus() == JobStatus.PAUSED) {
                assertPublishableFieldsPresent(job);
                job.setStatus(JobStatus.PENDING_APPROVAL);
                job.setSubmittedForApprovalAt(LocalDateTime.now(java.time.ZoneOffset.UTC));
                job.setSubmittedByUser(actor);
                submittedNow = true;
            }
        }

        Job saved = jobRepository.save(job);
        if (submittedNow) {
            recordApprovalHistory(saved, "SUBMITTED_FOR_APPROVAL", previousStatus, JobStatus.PENDING_APPROVAL, null, actor);
            notifyCompanyAdminsOfSubmission(saved, actor);
        }
        auditLogService.record(
                currentUser,
                "JOB_UPDATED",
                "JOB",
                saved.getId(),
                "Updated job opening '" + saved.getTitle() + "'"
        );
        return toJobResponseWithHistory(saved, applicationRepository.countByJobId(saved.getId()));
    }

    @Transactional
    public JobResponse submitForApproval(Long jobId, AuthenticatedUser currentUser) {
        Job job = findAuthorizedJob(jobId, currentUser);
        if (job.getStatus() == JobStatus.PENDING_APPROVAL) {
            throw new BadRequestException("This job opening is already pending Company Admin approval.");
        }
        if (job.getStatus() == JobStatus.ARCHIVED || job.getStatus() == JobStatus.OPEN) {
            throw new BadRequestException("Only draft, changes-requested, paused, or closed openings can be submitted for approval.");
        }
        assertPublishableFieldsPresent(job);
        User actor = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        JobStatus previous = job.getStatus();
        job.setStatus(JobStatus.PENDING_APPROVAL);
        job.setSubmittedForApprovalAt(LocalDateTime.now(java.time.ZoneOffset.UTC));
        job.setSubmittedByUser(actor);
        Job saved = jobRepository.save(job);
        recordApprovalHistory(saved, "SUBMITTED_FOR_APPROVAL", previous, JobStatus.PENDING_APPROVAL, null, actor);
        notifyCompanyAdminsOfSubmission(saved, actor);
        auditLogService.record(
                currentUser,
                "JOB_SUBMITTED_FOR_APPROVAL",
                "JOB",
                saved.getId(),
                "Submitted job opening '" + saved.getTitle() + "' for approval (" + previous.name() + " -> PENDING_APPROVAL)"
        );
        return toJobResponseWithHistory(saved, applicationRepository.countByJobId(saved.getId()));
    }

    @Transactional
    public JobResponse publishJob(Long jobId, AuthenticatedUser currentUser) {
        Job job = findAuthorizedJob(jobId, currentUser);
        if (currentUser.getRole() == Role.RECRUITER
                && (job.getStatus() == JobStatus.PENDING_APPROVAL || job.getStatus() == JobStatus.CHANGES_REQUESTED)) {
            throw new ForbiddenException("Only a Company Admin can approve and publish this job opening.");
        }
        if (job.getStatus() == JobStatus.ARCHIVED) {
            throw new BadRequestException("Archived jobs cannot be published.");
        }
        if (job.getModerationStatus() == JobModerationStatus.HIDDEN_BY_ADMIN) {
            throw new BadRequestException("This job has been hidden by a platform administrator and cannot be published.");
        }
        assertCompanyOperational(job.getCompany());
        if (job.getApplicationDeadline() != null && job.getApplicationDeadline().isBefore(LocalDate.now())) {
            throw new BadRequestException("Update the closing date before publishing this job.");
        }
        if (job.getOpeningDate() != null && job.getApplicationDeadline() != null
                && !job.getApplicationDeadline().isAfter(job.getOpeningDate())) {
            throw new BadRequestException("Closing date must be after the opening date.");
        }
        assertPublishableFieldsPresent(job);
        JobStatus previous = job.getStatus();
        job.setStatus(JobStatus.OPEN);
        if (job.getPublishedAt() == null) {
            job.setPublishedAt(LocalDateTime.now());
        }
        Job saved = jobRepository.save(job);
        auditLogService.record(
                currentUser,
                "JOB_PUBLISHED",
                "JOB",
                saved.getId(),
                "Published job opening '" + saved.getTitle() + "' (" + previous.name() + " -> OPEN)"
        );
        return JobResponse.from(saved, applicationRepository.countByJobId(saved.getId()));
    }

    @Transactional
    public JobResponse markJobFilled(Long jobId, AuthenticatedUser currentUser) {
        Job job = findAuthorizedJob(jobId, currentUser);
        if (job.getStatus() != JobStatus.OPEN && job.getStatus() != JobStatus.PAUSED) {
            throw new BadRequestException("Only published or paused job openings can be marked as filled.");
        }
        JobStatus previous = job.getStatus();
        job.setStatus(JobStatus.FILLED);
        Job saved = jobRepository.save(job);
        auditLogService.record(
                currentUser,
                "JOB_FILLED",
                "JOB",
                saved.getId(),
                "Marked job opening '" + saved.getTitle() + "' as filled (" + previous.name() + " -> FILLED)"
        );
        return JobResponse.from(saved, applicationRepository.countByJobId(saved.getId()));
    }

    @Transactional
    public JobResponse duplicateJob(Long jobId, AuthenticatedUser currentUser) {
        Job source = findAuthorizedJob(jobId, currentUser);
        Recruiter ownerRecruiter = source.getRecruiter();
        if (currentUser.getRole() == Role.RECRUITER) {
            ownerRecruiter = recruiterRepository.findByUserId(currentUser.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Recruiter profile not found."));
        }

        Job copy = new Job();
        copy.setCompany(source.getCompany());
        copy.setRecruiter(ownerRecruiter);
        String baseTitle = source.getTitle() != null ? source.getTitle().trim() : "Untitled Job";
        String copySuffix = " (Copy)";
        String copiedTitle = baseTitle.length() + copySuffix.length() > 160
                ? baseTitle.substring(0, 160 - copySuffix.length()).trim() + copySuffix
                : baseTitle + copySuffix;
        copy.setTitle(copiedTitle);
        copy.setDescription(source.getDescription());
        copy.setResponsibilities(source.getResponsibilities());
        copy.setBenefits(source.getBenefits());
        copy.setDepartment(source.getDepartment());
        copy.setJobCategory(source.getJobCategory());
        copy.setLocation(source.getLocation());
        copy.setCountry(source.getCountry());
        copy.setState(source.getState());
        copy.setCity(source.getCity());
        copy.setOfficeLocation(source.getOfficeLocation());
        copy.setEmploymentType(source.getEmploymentType());
        copy.setWorkMode(source.getWorkMode());
        copy.setMinSalary(source.getMinSalary());
        copy.setMaxSalary(source.getMaxSalary());
        copy.setSalaryPeriod(source.getSalaryPeriod());
        copy.setCurrency(source.getCurrency());
        copy.setSalaryNegotiable(source.isSalaryNegotiable());
        copy.setEducationalQualification(source.getEducationalQualification());
        copy.setQualifications(source.getQualifications());
        copy.setExperienceLevel(source.getExperienceLevel());
        copy.setMinExperience(source.getMinExperience());
        copy.setMaxExperience(source.getMaxExperience());
        copy.setVacancies(source.getVacancies());
        copy.setHiringManager(source.getHiringManager());
        copy.setAssignedRecruiterIds(source.getAssignedRecruiterIds());
        copy.setAssignedInterviewerIds(source.getAssignedInterviewerIds());
        copy.setInterviewRounds(source.getInterviewRounds());
        copy.setScreeningCriteria(source.getScreeningCriteria());
        copy.setScreeningQuestions(source.getScreeningQuestions());
        copy.setRequiredDocuments(source.getRequiredDocuments());
        copy.setOpeningDate(source.getOpeningDate());
        copy.setApplicationDeadline(source.getApplicationDeadline());
        copy.setStatus(JobStatus.DRAFT);
        copy.setPublishedAt(null);
        copy.setReported(false);
        copy.setModerationStatus(JobModerationStatus.CLEAR);

        List<Skill> required = source.getJobSkills().stream()
                .filter(JobSkill::isRequired)
                .map(JobSkill::getSkill)
                .toList();
        List<Skill> preferred = source.getJobSkills().stream()
                .filter(js -> !js.isRequired())
                .map(JobSkill::getSkill)
                .toList();
        copy.replaceSkills(required, preferred);

        Job saved = jobRepository.save(copy);
        auditLogService.record(
                currentUser,
                "JOB_DUPLICATED",
                "JOB",
                saved.getId(),
                "Duplicated job #" + source.getId() + " into new draft '" + saved.getTitle() + "'"
        );
        return JobResponse.from(saved, 0L);
    }

    @Transactional
    public JobResponse closeJob(Long jobId, AuthenticatedUser currentUser) {
        Job job = findAuthorizedJob(jobId, currentUser);
        if (job.getStatus() == JobStatus.ARCHIVED) {
            throw new BadRequestException("Archived jobs cannot be moved to CLOSED.");
        }
        JobStatus previous = job.getStatus();
        job.setStatus(JobStatus.CLOSED);
        Job saved = jobRepository.save(job);
        auditLogService.record(
                currentUser,
                "JOB_CLOSED",
                "JOB",
                saved.getId(),
                "Closed job opening '" + saved.getTitle() + "' (" + previous.name() + " -> CLOSED)"
        );
        return JobResponse.from(saved, applicationRepository.countByJobId(saved.getId()));
    }

    @Transactional
    public JobResponse archiveJob(Long jobId, AuthenticatedUser currentUser) {
        Job job = findAuthorizedJob(jobId, currentUser);
        JobStatus previous = job.getStatus();
        job.setStatus(JobStatus.ARCHIVED);
        Job saved = jobRepository.save(job);
        auditLogService.record(
                currentUser,
                "JOB_ARCHIVED",
                "JOB",
                saved.getId(),
                "Archived job opening '" + saved.getTitle() + "' (" + previous.name() + " -> ARCHIVED)"
        );
        return JobResponse.from(saved, applicationRepository.countByJobId(saved.getId()));
    }

    public Job findAuthorizedJob(Long jobId, AuthenticatedUser currentUser) {
        Job job = jobRepository.findWithDetailsById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job opening not found."));
        if (currentUser.getRole().isPlatformAdmin()) {
            return job;
        }
        if (currentUser.getRole() == Role.COMPANY_ADMIN) {
            Company ownedCompany = requireOwnedCompany(currentUser.getId());
            if (!job.getCompany().getId().equals(ownedCompany.getId())) {
                throw new ForbiddenException("You do not have permission to manage this job opening.");
            }
            return job;
        }
        if (job.getRecruiter() == null || !job.getRecruiter().getUser().getId().equals(currentUser.getId())) {
            throw new ForbiddenException("You do not have permission to manage this job opening.");
        }
        return job;
    }

    public Job findApplicationAuthorizedJob(Long jobId, AuthenticatedUser currentUser) {
        if (currentUser.getRole().isPlatformAdmin() || currentUser.getRole() == Role.COMPANY_ADMIN) {
            return findAuthorizedJob(jobId, currentUser);
        }
        Job job = jobRepository.findWithDetailsById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job opening not found."));
        Recruiter recruiter = recruiterRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new ForbiddenException("You do not have permission to review applications for this job."));
        if (!job.getCompany().getId().equals(recruiter.getCompany().getId())
                || !isRecruiterAssignedToJob(job, recruiter.getId())) {
            throw new ForbiddenException("You do not have permission to review applications for this job.");
        }
        return job;
    }

    public static boolean isRecruiterAssignedToJob(Job job, Long recruiterId) {
        if (job == null || recruiterId == null) {
            return false;
        }
        if (job.getRecruiter() != null && recruiterId.equals(job.getRecruiter().getId())) {
            return true;
        }
        return parseIdList(job.getAssignedRecruiterIds()).contains(recruiterId);
    }

    private static List<Long> parseIdList(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        for (String token : raw.split(",")) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) continue;
            try {
                ids.add(Long.parseLong(trimmed));
            } catch (NumberFormatException ignored) {
                // Skip malformed token safely
            }
        }
        return ids;
    }

    public List<User> resolveNotificationRecipients(Job job) {
        Map<Long, User> recipients = new LinkedHashMap<>();
        if (job.getRecruiter() != null && job.getRecruiter().getUser() != null) {
            recipients.put(job.getRecruiter().getUser().getId(), job.getRecruiter().getUser());
        }
        List<Long> assignedIds = parseIdList(job.getAssignedRecruiterIds());
        if (!assignedIds.isEmpty()) {
            recruiterRepository.findAllById(assignedIds).forEach(r -> {
                if (r.getCompany().getId().equals(job.getCompany().getId())
                        && r.getUser() != null && r.getUser().isActive()) {
                    recipients.putIfAbsent(r.getUser().getId(), r.getUser());
                }
            });
        }
        if (recipients.isEmpty()) {
            companyAdminRepository.findAllByCompanyId(job.getCompany().getId()).stream()
                    .map(CompanyAdmin::getUser)
                    .filter(u -> u != null && u.isActive())
                    .findFirst()
                    .ifPresent(u -> recipients.put(u.getId(), u));
        }
        return List.copyOf(recipients.values());
    }

    // -------------------------------------------------------------------------
    // Company Admin Job Opening Management
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public CompanyAdminJobDashboardResponse getCompanyAdminJobDashboard(AuthenticatedUser currentUser) {
        Company company = requireOwnedCompany(currentUser.getId());
        List<Job> companyJobs = jobRepository.findAllByCompanyIdOrderByCreatedAtDesc(company.getId());

        long totalJobs = companyJobs.size();
        long publishedJobs = companyJobs.stream().filter(j -> j.getStatus() == JobStatus.OPEN).count();
        long draftJobs = companyJobs.stream().filter(j -> j.getStatus() == JobStatus.DRAFT).count();
        long pausedJobs = companyJobs.stream().filter(j -> j.getStatus() == JobStatus.PAUSED).count();
        long closedJobs = companyJobs.stream().filter(j -> j.getStatus() == JobStatus.CLOSED).count();

        Map<Long, Long> appCounts = new LinkedHashMap<>();
        long totalApplications = 0L;
        for (Job job : companyJobs) {
            long count = applicationRepository.countByJobId(job.getId());
            appCounts.put(job.getId(), count);
            totalApplications += count;
        }

        List<JobResponse> recentJobs = companyJobs.stream()
                .limit(5)
                .map(j -> JobResponse.from(j, appCounts.getOrDefault(j.getId(), 0L)))
                .toList();

        List<String> departments = companyJobs.stream()
                .map(Job::getDepartment)
                .filter(d -> d != null && !d.isBlank())
                .map(String::trim)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();

        return new CompanyAdminJobDashboardResponse(
                CompanySummary.from(company),
                totalJobs,
                publishedJobs,
                draftJobs,
                pausedJobs,
                closedJobs,
                totalApplications,
                recentJobs,
                departments
        );
    }

    @Transactional(readOnly = true)
    public CompanyJobPageResponse listCompanyJobs(
            AuthenticatedUser currentUser,
            String query,
            JobStatus status,
            String department,
            EmploymentType employmentType,
            WorkMode workMode,
            String sortBy,
            String sortDir,
            int page,
            int size
    ) {
        Company company = requireOwnedCompany(currentUser.getId());
        List<Job> companyJobs = jobRepository.findAllByCompanyIdOrderByCreatedAtDesc(company.getId());

        String qNorm = normalizeFilter(query);
        String deptNorm = normalizeFilter(department);

        List<Job> filtered = companyJobs.stream()
                .filter(j -> status == null || j.getStatus() == status)
                .filter(j -> deptNorm == null || containsIgnoreCase(j.getDepartment(), deptNorm))
                .filter(j -> employmentType == null || j.getEmploymentType() == employmentType)
                .filter(j -> workMode == null || j.getWorkMode() == workMode)
                .filter(j -> qNorm == null || matchesCompanyJobSearch(j, qNorm))
                .toList();

        Map<Long, Long> appCounts = new LinkedHashMap<>();
        for (Job j : filtered) {
            appCounts.put(j.getId(), applicationRepository.countByJobId(j.getId()));
        }

        List<Job> sorted = sortCompanyJobs(filtered, appCounts, sortBy, sortDir);

        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        long totalItems = sorted.size();
        int totalPages = totalItems == 0 ? 1 : (int) Math.ceil((double) totalItems / safeSize);
        if (safePage >= totalPages) {
            safePage = Math.max(totalPages - 1, 0);
        }

        int fromIndex = safePage * safeSize;
        int toIndex = Math.min(fromIndex + safeSize, sorted.size());
        List<JobResponse> items = sorted.subList(fromIndex, toIndex).stream()
                .map(j -> JobResponse.from(j, appCounts.getOrDefault(j.getId(), 0L)))
                .toList();

        return new CompanyJobPageResponse(items, safePage, safeSize, totalItems, totalPages);
    }

    @Transactional(readOnly = true)
    public JobResponse getCompanyJobDetails(Long jobId, AuthenticatedUser currentUser) {
        Job job = requireOwnedCompanyJob(jobId, currentUser);
        return JobResponse.from(job, applicationRepository.countByJobId(job.getId()));
    }

    @Transactional(readOnly = true)
    public JobResponse previewCompanyJob(Long jobId, AuthenticatedUser currentUser) {
        Job job = requireOwnedCompanyJob(jobId, currentUser);
        return JobResponse.from(job, applicationRepository.countByJobId(job.getId()));
    }

    @Transactional(readOnly = true)
    public JobApplicationCountResponse getCompanyJobApplicationCount(Long jobId, AuthenticatedUser currentUser) {
        Job job = requireOwnedCompanyJob(jobId, currentUser);
        long count = applicationRepository.countByJobId(job.getId());
        return new JobApplicationCountResponse(
                job.getId(),
                job.getTitle(),
                job.getStatus(),
                count,
                job.getPublishedAt()
        );
    }

    @Transactional
    public JobResponse createCompanyJob(CreateJobRequest request, AuthenticatedUser currentUser) {
        Company company = requireOwnedCompany(currentUser.getId());
        assertCompanyOperational(company);
        validateCompanyJobPayload(request);

        boolean publish = Boolean.TRUE.equals(request.publishImmediately());
        if (publish && request.applicationDeadline() != null
                && request.applicationDeadline().isBefore(LocalDate.now())) {
            throw new BadRequestException("Application deadline cannot be in the past when publishing a job.");
        }

        Job job = new Job();
        job.setCompany(company);
        applyCompanyJobPayload(job, request, company);
        job.setStatus(publish ? JobStatus.OPEN : JobStatus.DRAFT);
        job.setPublishedAt(publish ? LocalDateTime.now() : null);

        Job saved = jobRepository.save(job);
        auditLogService.record(
                currentUser,
                "COMPANY_JOB_CREATED",
                "JOB",
                saved.getId(),
                "Company Admin created job opening '" + saved.getTitle() + "' (" + saved.getStatus().name() + ")"
        );
        return JobResponse.from(saved, 0L);
    }

    @Transactional
    public JobResponse updateCompanyJob(Long jobId, UpdateJobRequest request, AuthenticatedUser currentUser) {
        Job job = requireOwnedCompanyJob(jobId, currentUser);
        if (job.getStatus() == JobStatus.ARCHIVED) {
            throw new BadRequestException("Archived job openings cannot be edited.");
        }
        validateCompanyJobPayload(request);
        if (job.getStatus() == JobStatus.OPEN
                && request.applicationDeadline() != null
                && request.applicationDeadline().isBefore(LocalDate.now())) {
            throw new BadRequestException("Application deadline cannot be in the past for a published job.");
        }

        applyCompanyJobPayload(job, request, job.getCompany());
        Job saved = jobRepository.save(job);
        auditLogService.record(
                currentUser,
                "COMPANY_JOB_UPDATED",
                "JOB",
                saved.getId(),
                "Company Admin updated job opening '" + saved.getTitle() + "'"
        );
        return JobResponse.from(saved, applicationRepository.countByJobId(saved.getId()));
    }

    @Transactional
    public JobResponse pauseJob(Long jobId, AuthenticatedUser currentUser) {
        Job job = findAuthorizedJob(jobId, currentUser);
        if (job.getStatus() != JobStatus.OPEN) {
            throw new BadRequestException("Only published (OPEN) job openings can be paused.");
        }
        job.setStatus(JobStatus.PAUSED);
        Job saved = jobRepository.save(job);
        auditLogService.record(
                currentUser,
                "JOB_PAUSED",
                "JOB",
                saved.getId(),
                "Paused hiring for job opening '" + saved.getTitle() + "'"
        );
        return JobResponse.from(saved, applicationRepository.countByJobId(saved.getId()));
    }

    @Transactional
    public JobResponse reopenJob(Long jobId, AuthenticatedUser currentUser) {
        Job job = findAuthorizedJob(jobId, currentUser);
        if (job.getStatus() != JobStatus.PAUSED
                && job.getStatus() != JobStatus.CLOSED
                && job.getStatus() != JobStatus.FILLED) {
            throw new BadRequestException("Only paused, closed, or filled job openings can be reopened.");
        }
        if (job.getModerationStatus() == JobModerationStatus.HIDDEN_BY_ADMIN) {
            throw new BadRequestException("This job has been hidden by a platform administrator and cannot be reopened.");
        }
        assertCompanyOperational(job.getCompany());
        if (job.getApplicationDeadline() != null && job.getApplicationDeadline().isBefore(LocalDate.now())) {
            throw new BadRequestException("Update the application deadline before reopening this job.");
        }
        JobStatus previous = job.getStatus();
        job.setStatus(JobStatus.OPEN);
        if (job.getPublishedAt() == null) {
            job.setPublishedAt(LocalDateTime.now());
        }
        Job saved = jobRepository.save(job);
        auditLogService.record(
                currentUser,
                "JOB_REOPENED",
                "JOB",
                saved.getId(),
                "Reopened job opening '" + saved.getTitle() + "' (" + previous.name() + " -> OPEN)"
        );
        return JobResponse.from(saved, applicationRepository.countByJobId(saved.getId()));
    }

    @Transactional
    public void deleteDraftJob(Long jobId, AuthenticatedUser currentUser) {
        Job job = requireOwnedCompanyJob(jobId, currentUser);
        if (job.getStatus() != JobStatus.DRAFT) {
            throw new BadRequestException("Only draft job openings can be deleted. Pause or close active jobs instead.");
        }
        long existingApps = applicationRepository.countByJobId(job.getId());
        if (existingApps > 0) {
            throw new BadRequestException("Cannot delete a job opening that already has candidate applications.");
        }
        String deletedTitle = job.getTitle();
        jobRepository.delete(job);
        auditLogService.record(
                currentUser,
                "JOB_DELETED",
                "JOB",
                jobId,
                "Company Admin deleted draft job opening '" + deletedTitle + "'"
        );
    }

    public Job requireOwnedCompanyJob(Long jobId, AuthenticatedUser currentUser) {
        Company ownedCompany = requireOwnedCompany(currentUser.getId());
        Job job = jobRepository.findWithDetailsById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job opening not found."));
        if (!job.getCompany().getId().equals(ownedCompany.getId())) {
            throw new ForbiddenException("Access denied: this job opening belongs to another company.");
        }
        return job;
    }

    public User resolvePrimaryOwnerUser(Job job) {
        if (job.getRecruiter() != null) {
            return job.getRecruiter().getUser();
        }
        return companyAdminRepository.findAllByCompanyId(job.getCompany().getId()).stream()
                .map(CompanyAdmin::getUser)
                .findFirst()
                .orElse(null);
    }

    private Recruiter resolveOwnerRecruiter(JobUpsertRequest request, AuthenticatedUser currentUser) {
        if (currentUser.getRole().isPlatformAdmin()) {
            if (request.recruiterId() == null) {
                throw new BadRequestException("Administrators must specify a recruiterId when creating a job.");
            }
            return recruiterRepository.findById(request.recruiterId())
                    .orElseThrow(() -> new ResourceNotFoundException("Assigned recruiter profile not found."));
        }
        if (currentUser.getRole() == Role.COMPANY_ADMIN) {
            Company ownedCompany = requireOwnedCompany(currentUser.getId());
            if (request.recruiterId() != null) {
                Recruiter recruiter = recruiterRepository.findById(request.recruiterId())
                        .orElseThrow(() -> new ResourceNotFoundException("Assigned recruiter profile not found."));
                if (!recruiter.getCompany().getId().equals(ownedCompany.getId())) {
                    throw new ForbiddenException("You cannot assign a recruiter from another company.");
                }
                return recruiter;
            }
            return recruiterRepository.findAllByCompanyIdOrderByUserFullNameAsc(ownedCompany.getId()).stream()
                    .findFirst()
                    .orElseThrow(() -> new BadRequestException(
                            "Create or invite at least one recruiter in your company before posting a job."
                    ));
        }
        return recruiterRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter profile not found."));
    }

    public Company requireOwnedCompany(Long userId) {
        CompanyAdmin companyAdmin = companyAdminRepository.findByUserId(userId)
                .orElseThrow(() -> new ForbiddenException("Company administrator account is not linked to a company."));
        return companyAdmin.getCompany();
    }

    private static void assertCompanyOperational(Company company) {
        if (!company.isActive() || company.getApprovalStatus() != CompanyApprovalStatus.APPROVED) {
            throw new BadRequestException("Only active, approved companies can create or publish job openings.");
        }
    }

    private static boolean isPubliclyVisibleJob(Job job) {
        return job.getCompany().isActive()
                && job.getCompany().getApprovalStatus() == CompanyApprovalStatus.APPROVED
                && job.getModerationStatus() != JobModerationStatus.HIDDEN_BY_ADMIN;
    }

    private void applyFields(Job job, JobUpsertRequest request) {
        job.setTitle(request.title().trim());
        job.setDescription(request.description().trim());
        job.setDepartment(trimToNull(request.department()));
        job.setLocation(request.location().trim());
        job.setEmploymentType(request.employmentType());
        job.setWorkMode(request.workMode() != null ? request.workMode() : WorkMode.ONSITE);
        job.setMinSalary(request.minSalary());
        job.setMaxSalary(request.maxSalary());
        job.setMinExperience(request.minExperience() != null ? request.minExperience() : 0);
        job.setApplicationDeadline(request.applicationDeadline());

        if (request.responsibilities() != null) {
            job.setResponsibilities(trimToNull(request.responsibilities()));
        }
        if (request.benefits() != null) {
            job.setBenefits(trimToNull(request.benefits()));
        }
        if (request.qualifications() != null) {
            String trimmedQual = trimToNull(request.qualifications());
            job.setQualifications(trimmedQual);
            job.setEducationalQualification(
                    trimmedQual != null && trimmedQual.length() > 255
                            ? trimmedQual.substring(0, 255)
                            : trimmedQual
            );
        }
        if (request.experienceLevel() != null) {
            job.setExperienceLevel(trimToNull(request.experienceLevel()));
        }
        if (request.maxExperience() != null) {
            job.setMaxExperience(request.maxExperience());
        } else if (request.responsibilities() != null || request.headcount() != null || request.benefits() != null) {
            job.setMaxExperience(null);
        }
        if (request.headcount() != null) {
            job.setVacancies(request.headcount());
        }
        if (request.hiringManager() != null) {
            job.setHiringManager(trimToNull(request.hiringManager()));
        }
        if (request.currency() != null) {
            String curr = trimToNull(request.currency());
            job.setCurrency(curr != null ? curr.toUpperCase(Locale.ROOT) : "USD");
        }
        if (request.salaryPeriod() != null) {
            job.setSalaryPeriod(request.salaryPeriod());
        }
        if (request.salaryNegotiable() != null) {
            job.setSalaryNegotiable(Boolean.TRUE.equals(request.salaryNegotiable()));
        }
        if (request.openingDate() != null || request.screeningQuestions() != null || request.requiredDocuments() != null) {
            job.setOpeningDate(request.openingDate());
        }
        if (request.screeningQuestions() != null) {
            job.setScreeningQuestions(serializeStringList(request.screeningQuestions()));
        }
        if (request.requiredDocuments() != null) {
            job.setRequiredDocuments(serializeStringList(request.requiredDocuments()));
        }
        if (request.assignedRecruiterIds() != null) {
            List<Recruiter> validRecruiters = resolveValidCompanyRecruiters(
                    request.assignedRecruiterIds(), job.getCompany().getId());
            job.setAssignedRecruiterIds(joinIdList(validRecruiters.stream().map(Recruiter::getId).toList()));
        }
        if (request.assignedInterviewerIds() != null) {
            List<User> validInterviewers = resolveValidCompanyInterviewers(
                    request.assignedInterviewerIds(), job.getCompany().getId());
            job.setAssignedInterviewerIds(joinIdList(validInterviewers.stream().map(User::getId).toList()));
        }

        List<Skill> required = resolveSkills(request.requiredSkills());
        List<Skill> preferred = request.preferredSkills() != null ? resolveSkills(request.preferredSkills()) : List.of();
        job.replaceSkills(required, preferred);
    }

    private List<Skill> resolveSkills(List<String> rawSkills) {
        if (rawSkills == null || rawSkills.isEmpty()) {
            return List.of();
        }
        Map<String, String> uniqueNames = new LinkedHashMap<>();
        for (String raw : rawSkills) {
            if (raw == null) continue;
            String trimmed = raw.trim();
            if (!trimmed.isEmpty()) {
                uniqueNames.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
            }
        }
        List<Skill> skills = new ArrayList<>();
        for (String displayName : uniqueNames.values()) {
            Skill skill = skillRepository.findByNameIgnoreCase(displayName)
                    .orElseGet(() -> {
                        Skill created = new Skill();
                        created.setName(displayName);
                        created.setCategory("GENERAL");
                        return skillRepository.save(created);
                    });
            skills.add(skill);
        }
        return skills;
    }

    private static void validateManagedJobPayload(JobUpsertRequest request) {
        if (request.minSalary() != null && request.maxSalary() != null
                && request.minSalary().compareTo(request.maxSalary()) > 0) {
            throw new BadRequestException("Minimum salary cannot exceed maximum salary.");
        }
        if (request.minExperience() != null && request.maxExperience() != null
                && request.minExperience() > request.maxExperience()) {
            throw new BadRequestException("Minimum experience cannot exceed maximum experience.");
        }
        if (request.openingDate() != null && request.applicationDeadline() != null
                && !request.applicationDeadline().isAfter(request.openingDate())) {
            throw new BadRequestException("Closing date must be after the opening date.");
        }
    }

    private static void assertPublishableFieldsPresent(Job job) {
        if (trimToNull(job.getTitle()) == null || job.getTitle().trim().length() < 3) {
            throw new BadRequestException("A valid job title is required before publishing.");
        }
        if (trimToNull(job.getDescription()) == null || job.getDescription().trim().length() < 10) {
            throw new BadRequestException("A detailed role summary (at least 10 characters) is required before publishing.");
        }
        if (trimToNull(job.getLocation()) == null) {
            throw new BadRequestException("Job location is required before publishing.");
        }
        if (job.getEmploymentType() == null || job.getWorkMode() == null) {
            throw new BadRequestException("Employment type and work mode are required before publishing.");
        }
        if (job.getVacancies() == null || job.getVacancies() < 1) {
            throw new BadRequestException("Headcount must be at least 1 before publishing.");
        }
    }

    private static String serializeStringList(List<String> values) {
        if (values == null) {
            return null;
        }
        List<String> cleaned = values.stream()
                .filter(v -> v != null && !v.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            return LIST_CODEC.writeValueAsString(cleaned);
        } catch (Exception ex) {
            return String.join("\n", cleaned);
        }
    }

    private void validateCompanyJobPayload(CompanyJobPayload request) {
        if (request.minSalary() != null && request.maxSalary() != null
                && request.minSalary().compareTo(request.maxSalary()) > 0) {
            throw new BadRequestException("Minimum salary cannot exceed maximum salary.");
        }
        if (request.minExperience() != null && request.maxExperience() != null
                && request.minExperience() > request.maxExperience()) {
            throw new BadRequestException("Minimum experience cannot exceed maximum experience.");
        }
        String resolvedLocation = composeLocationSummary(request);
        if (resolvedLocation.isBlank()) {
            throw new BadRequestException("Please specify at least a city, country, office location, or Remote work mode.");
        }
    }

    private void applyCompanyJobPayload(Job job, CompanyJobPayload request, Company company) {
        job.setTitle(request.title().trim());
        job.setDescription(request.description().trim());
        job.setResponsibilities(trimToNull(request.responsibilities()));
        job.setDepartment(trimToNull(request.department()));
        job.setJobCategory(trimToNull(request.jobCategory()));
        job.setEmploymentType(request.employmentType());
        job.setWorkMode(request.workMode() != null ? request.workMode() : WorkMode.ONSITE);

        job.setCountry(trimToNull(request.country()));
        job.setState(trimToNull(request.state()));
        job.setCity(trimToNull(request.city()));
        job.setOfficeLocation(trimToNull(request.officeLocation()));
        job.setLocation(composeLocationSummary(request));

        job.setMinSalary(request.minSalary());
        job.setMaxSalary(request.maxSalary());
        job.setSalaryPeriod(request.salaryPeriod() != null ? request.salaryPeriod() : SalaryPeriod.ANNUAL);
        String rawCurrency = trimToNull(request.currency());
        job.setCurrency(rawCurrency != null ? rawCurrency.toUpperCase(Locale.ROOT) : "USD");
        job.setSalaryNegotiable(Boolean.TRUE.equals(request.salaryNegotiable()));

        job.setEducationalQualification(trimToNull(request.educationalQualification()));
        job.setExperienceLevel(trimToNull(request.experienceLevel()));
        job.setMinExperience(request.minExperience() != null ? request.minExperience() : 0);
        job.setMaxExperience(request.maxExperience());

        job.setVacancies(request.vacancies() != null ? request.vacancies() : 1);
        job.setApplicationDeadline(request.applicationDeadline());
        job.setHiringManager(trimToNull(request.hiringManager()));
        job.setInterviewRounds(trimToNull(request.interviewRounds()));
        job.setScreeningCriteria(trimToNull(request.screeningCriteria()));

        List<Recruiter> validRecruiters = resolveValidCompanyRecruiters(request.assignedRecruiterIds(), company.getId());
        job.setRecruiter(validRecruiters.isEmpty() ? null : validRecruiters.get(0));
        job.setAssignedRecruiterIds(joinIdList(validRecruiters.stream().map(Recruiter::getId).toList()));

        List<User> validInterviewers = resolveValidCompanyInterviewers(request.assignedInterviewerIds(), company.getId());
        job.setAssignedInterviewerIds(joinIdList(validInterviewers.stream().map(User::getId).toList()));

        List<Skill> required = resolveSkills(request.requiredSkills());
        List<Skill> preferred = resolveSkills(request.preferredSkills());
        job.replaceSkills(required, preferred);
    }

    private List<Recruiter> resolveValidCompanyRecruiters(List<Long> recruiterIds, Long companyId) {
        if (recruiterIds == null || recruiterIds.isEmpty()) {
            return List.of();
        }
        Set<Long> uniqueIds = new LinkedHashSet<>(recruiterIds);
        List<Recruiter> resolved = new ArrayList<>();
        for (Long id : uniqueIds) {
            if (id == null) continue;
            Recruiter recruiter = recruiterRepository.findById(id)
                    .orElseThrow(() -> new BadRequestException("Assigned recruiter profile not found (id=" + id + ")."));
            if (!recruiter.getCompany().getId().equals(companyId)) {
                throw new ForbiddenException("Cannot assign a recruiter from another company.");
            }
            resolved.add(recruiter);
        }
        return resolved;
    }

    private List<User> resolveValidCompanyInterviewers(List<Long> userIds, Long companyId) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        Set<Long> uniqueIds = new LinkedHashSet<>(userIds);
        List<User> resolved = new ArrayList<>();
        for (Long id : uniqueIds) {
            if (id == null) continue;
            User user = userRepository.findById(id)
                    .orElseThrow(() -> new BadRequestException("Selected interviewer account not found (id=" + id + ")."));
            if (!user.isActive() || user.getRole() == Role.CANDIDATE) {
                throw new BadRequestException("Only active staff accounts can be assigned as interviewers.");
            }
            if (user.getRole() == Role.RECRUITER) {
                boolean sameCompany = recruiterRepository.findByUserId(user.getId())
                        .map(r -> r.getCompany().getId().equals(companyId))
                        .orElse(false);
                if (!sameCompany) {
                    throw new ForbiddenException("Cannot assign a recruiter from another company as an interviewer.");
                }
            }
            resolved.add(user);
        }
        return resolved;
    }

    private static String composeLocationSummary(CompanyJobPayload request) {
        String explicit = trimToNull(request.location());
        if (explicit != null) {
            return explicit.length() > 150 ? explicit.substring(0, 150) : explicit;
        }
        List<String> parts = new ArrayList<>();
        if (trimToNull(request.city()) != null) parts.add(request.city().trim());
        if (trimToNull(request.state()) != null) parts.add(request.state().trim());
        if (trimToNull(request.country()) != null) parts.add(request.country().trim());
        if (!parts.isEmpty()) {
            String joined = String.join(", ", parts);
            return joined.length() > 150 ? joined.substring(0, 150) : joined;
        }
        String office = trimToNull(request.officeLocation());
        if (office != null) {
            return office.length() > 150 ? office.substring(0, 150) : office;
        }
        if (request.workMode() == WorkMode.REMOTE) {
            return "Remote";
        }
        return "";
    }

    private static String joinIdList(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private static boolean matchesCompanyJobSearch(Job job, String qNorm) {
        return matchesQuery(job, qNorm)
                || containsIgnoreCase(job.getLocation(), qNorm)
                || containsIgnoreCase(job.getCity(), qNorm)
                || containsIgnoreCase(job.getCountry(), qNorm)
                || containsIgnoreCase(job.getJobCategory(), qNorm)
                || containsIgnoreCase(job.getHiringManager(), qNorm);
    }

    private static List<Job> sortCompanyJobs(
            List<Job> jobs,
            Map<Long, Long> appCounts,
            String sortBy,
            String sortDir
    ) {
        String field = sortBy == null ? "createdAt" : sortBy.trim();
        boolean asc = "asc".equalsIgnoreCase(sortDir);

        Comparator<Job> comparator = switch (field) {
            case "title" -> Comparator.comparing(j -> safeLower(j.getTitle()));
            case "department" -> Comparator.comparing(j -> safeLower(j.getDepartment()));
            case "employmentType" -> Comparator.comparing(j -> j.getEmploymentType().name());
            case "location" -> Comparator.comparing(j -> safeLower(j.getLocation()));
            case "vacancies" -> Comparator.comparing(j -> j.getVacancies() != null ? j.getVacancies() : 1);
            case "applications" -> Comparator.comparing(j -> appCounts.getOrDefault(j.getId(), 0L));
            case "status" -> Comparator.comparing(j -> j.getStatus().name());
            case "publishedAt" -> Comparator.comparing(
                    Job::getPublishedAt,
                    Comparator.nullsLast(Comparator.naturalOrder())
            );
            case "deadline" -> Comparator.comparing(
                    Job::getApplicationDeadline,
                    Comparator.nullsLast(Comparator.naturalOrder())
            );
            default -> Comparator.comparing(Job::getCreatedAt);
        };

        if (!asc) {
            comparator = comparator.reversed();
        }
        return jobs.stream().sorted(comparator).toList();
    }

    private static String safeLower(String val) {
        return val == null ? "" : val.toLowerCase(Locale.ROOT);
    }

    private static boolean matchesQuery(Job job, String qNorm) {
        return containsIgnoreCase(job.getTitle(), qNorm)
                || containsIgnoreCase(job.getDescription(), qNorm)
                || containsIgnoreCase(job.getDepartment(), qNorm)
                || containsIgnoreCase(job.getCompany().getName(), qNorm)
                || hasMatchingSkill(job, qNorm);
    }

    private static boolean hasMatchingSkill(Job job, String skillNorm) {
        return job.getJobSkills().stream()
                .anyMatch(js -> containsIgnoreCase(js.getSkill().getName(), skillNorm));
    }

    private static boolean containsIgnoreCase(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static String normalizeFilter(String value) {
        if (value == null) return null;
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Transactional(readOnly = true)
    public List<JobResponse> listPendingApprovalJobsForCompanyAdmin(AuthenticatedUser currentUser) {
        Company company = requireOwnedCompany(currentUser.getId());
        return jobRepository.findAllByCompanyIdOrderByCreatedAtDesc(company.getId()).stream()
                .filter(j -> j.getStatus() == JobStatus.PENDING_APPROVAL)
                .map(j -> toJobResponseWithHistory(j, applicationRepository.countByJobId(j.getId())))
                .toList();
    }

    @Transactional
    public JobResponse approveAndPublishCompanyJob(
            Long jobId,
            JobApprovalActionRequest request,
            AuthenticatedUser currentUser
    ) {
        Company company = requireOwnedCompany(currentUser.getId());
        Job job = jobRepository.findWithDetailsById(jobId)
                .filter(j -> j.getCompany().getId().equals(company.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Job opening not found for your company."));

        if (job.getStatus() != JobStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Only Pending Approval openings can be approved from the review queue.");
        }
        if (job.getModerationStatus() == JobModerationStatus.HIDDEN_BY_ADMIN) {
            throw new BadRequestException("This job has been hidden by a platform administrator and cannot be published.");
        }
        assertCompanyOperational(company);
        if (job.getApplicationDeadline() != null && job.getApplicationDeadline().isBefore(LocalDate.now())) {
            throw new BadRequestException("Closing date has passed; request changes so the recruiter updates the deadline.");
        }
        assertPublishableFieldsPresent(job);

        User reviewer = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer account not found."));
        String comment = request != null ? trimToNull(request.comment()) : null;

        job.setStatus(JobStatus.OPEN);
        if (job.getPublishedAt() == null) {
            job.setPublishedAt(LocalDateTime.now());
        }
        job.setReviewedAt(LocalDateTime.now(java.time.ZoneOffset.UTC));
        job.setReviewedByUser(reviewer);
        job.setReviewDecision("APPROVED");
        job.setReviewComments(comment);

        Job saved = jobRepository.save(job);
        recordApprovalHistory(saved, "APPROVED_AND_PUBLISHED", JobStatus.PENDING_APPROVAL, JobStatus.OPEN, comment, reviewer);
        notifyJobSubmitterOfDecision(saved, reviewer, true, comment);
        auditLogService.record(
                currentUser,
                "JOB_APPROVED_AND_PUBLISHED",
                "JOB",
                saved.getId(),
                "Company Admin approved and published job '" + saved.getTitle() + "'"
        );
        return toJobResponseWithHistory(saved, applicationRepository.countByJobId(saved.getId()));
    }

    @Transactional
    public JobResponse requestChangesForCompanyJob(
            Long jobId,
            JobApprovalActionRequest request,
            AuthenticatedUser currentUser
    ) {
        Company company = requireOwnedCompany(currentUser.getId());
        Job job = jobRepository.findWithDetailsById(jobId)
                .filter(j -> j.getCompany().getId().equals(company.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Job opening not found for your company."));

        if (job.getStatus() != JobStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Changes can only be requested on Pending Approval openings.");
        }
        String comment = request != null ? trimToNull(request.comment()) : null;
        if (comment == null) {
            throw new BadRequestException("Please provide a comment explaining the requested changes.");
        }

        User reviewer = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer account not found."));

        job.setStatus(JobStatus.CHANGES_REQUESTED);
        job.setReviewedAt(LocalDateTime.now(java.time.ZoneOffset.UTC));
        job.setReviewedByUser(reviewer);
        job.setReviewDecision("CHANGES_REQUESTED");
        job.setReviewComments(comment);

        Job saved = jobRepository.save(job);
        recordApprovalHistory(saved, "CHANGES_REQUESTED", JobStatus.PENDING_APPROVAL, JobStatus.CHANGES_REQUESTED, comment, reviewer);
        notifyJobSubmitterOfDecision(saved, reviewer, false, comment);
        auditLogService.record(
                currentUser,
                "JOB_CHANGES_REQUESTED",
                "JOB",
                saved.getId(),
                "Company Admin requested changes for job '" + saved.getTitle() + "'"
        );
        return toJobResponseWithHistory(saved, applicationRepository.countByJobId(saved.getId()));
    }

    private JobResponse toJobResponseWithHistory(Job job, long applicationCount) {
        List<JobApprovalHistory> history = approvalHistoryRepository.findAllByJobIdOrderByCreatedAtDescIdDesc(job.getId());
        return JobResponse.from(job, applicationCount, history);
    }

    private void recordApprovalHistory(
            Job job,
            String action,
            JobStatus fromStatus,
            JobStatus toStatus,
            String comment,
            User actor
    ) {
        JobApprovalHistory entry = new JobApprovalHistory();
        entry.setJob(job);
        entry.setAction(action);
        entry.setFromStatus(fromStatus);
        entry.setToStatus(toStatus);
        entry.setComment(comment);
        entry.setActorUser(actor);
        approvalHistoryRepository.save(entry);
    }

    private void notifyCompanyAdminsOfSubmission(Job job, User submitter) {
        try {
            List<CompanyAdmin> admins = companyAdminRepository.findAllByCompanyId(job.getCompany().getId());
            for (CompanyAdmin admin : admins) {
                User adminUser = admin.getUser();
                if (adminUser != null && adminUser.isActive() && !adminUser.getId().equals(submitter.getId())) {
                    notificationService.createNotification(
                            adminUser,
                            NotificationType.SYSTEM,
                            "Job pending approval: " + job.getTitle(),
                            submitter.getFullName() + " submitted \"" + job.getTitle() + "\" for Company Admin approval.",
                            "JOB",
                            job.getId()
                    );
                    emailService.sendEmailAsync(
                            adminUser.getEmail(),
                            emailTemplateService.jobSubmittedForApproval(
                                    job.getCompany().getName(),
                                    job.getTitle(),
                                    submitter.getFullName(),
                                    emailService.getFrontendBaseUrl() + "/company/jobs"
                            ),
                            "job-submit-" + job.getId() + "-" + job.getSubmittedForApprovalAt()
                    );
                }
            }
        } catch (Exception ignored) {
            // Never fail job submission if notification delivery fails
        }
    }

    private void notifyJobSubmitterOfDecision(Job job, User reviewer, boolean approved, String comment) {
        try {
            User recipient = job.getSubmittedByUser();
            if (recipient == null && job.getRecruiter() != null) {
                recipient = job.getRecruiter().getUser();
            }
            if (recipient != null && recipient.isActive()) {
                String title = approved
                        ? "Job approved & published: " + job.getTitle()
                        : "Changes requested for job: " + job.getTitle();
                String message = approved
                        ? reviewer.getFullName() + " approved and published \"" + job.getTitle() + "\"."
                        : reviewer.getFullName() + " requested changes on \"" + job.getTitle() + "\": " + comment;
                notificationService.createNotification(
                        recipient,
                        NotificationType.SYSTEM,
                        title,
                        message,
                        "JOB",
                        job.getId()
                );
                var emailContent = approved
                        ? emailTemplateService.jobApprovedAndPublished(
                                job.getCompany().getName(),
                                job.getTitle(),
                                reviewer.getFullName(),
                                comment,
                                emailService.getFrontendBaseUrl() + "/jobs/" + job.getId())
                        : emailTemplateService.jobChangesRequested(
                                job.getCompany().getName(),
                                job.getTitle(),
                                reviewer.getFullName(),
                                comment,
                                emailService.getFrontendBaseUrl() + "/manage/jobs");
                emailService.sendEmailAsync(
                        recipient.getEmail(),
                        emailContent,
                        "job-decision-" + job.getId() + "-" + (approved ? "approved" : "changes") + "-" + job.getReviewedAt()
                );
            }
        } catch (Exception ignored) {
            // Never fail review decision if notification delivery fails
        }
    }
}
