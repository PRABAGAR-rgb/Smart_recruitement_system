package com.ats.recruitment.service;

import com.ats.recruitment.config.OnboardingProperties;
import com.ats.recruitment.dto.request.CreateOnboardingTaskRequest;
import com.ats.recruitment.dto.request.OnboardingTemplateDto;
import com.ats.recruitment.dto.request.UpdateOnboardingHandoffRequest;
import com.ats.recruitment.dto.request.UpdateOnboardingTaskRequest;
import com.ats.recruitment.dto.response.CandidateOnboardingResponse;
import com.ats.recruitment.dto.response.InterviewerOption;
import com.ats.recruitment.dto.response.StaffOnboardingHandoffResponse;
import com.ats.recruitment.entity.NotificationType;
import com.ats.recruitment.entity.Offer;
import com.ats.recruitment.entity.OnboardingHandoff;
import com.ats.recruitment.entity.OnboardingStatus;
import com.ats.recruitment.entity.OnboardingTask;
import com.ats.recruitment.entity.OnboardingTaskStatus;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.OnboardingHandoffRepository;
import com.ats.recruitment.repository.OnboardingTaskRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Manages staff onboarding handoffs created upon offer acceptance and non-sensitive checklist tasks.
 */
@Service
public class OnboardingService {

    private final OnboardingHandoffRepository handoffRepository;
    private final OnboardingTaskRepository taskRepository;
    private final UserRepository userRepository;
    private final JobService jobService;
    private final OnboardingProperties onboardingProperties;
    private final NotificationService notificationService;
    private final SystemSettingsService systemSettingsService;
    private final AuditLogService auditLogService;

    public OnboardingService(
            OnboardingHandoffRepository handoffRepository,
            OnboardingTaskRepository taskRepository,
            UserRepository userRepository,
            JobService jobService,
            OnboardingProperties onboardingProperties,
            NotificationService notificationService,
            SystemSettingsService systemSettingsService,
            AuditLogService auditLogService
    ) {
        this.handoffRepository = handoffRepository;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.jobService = jobService;
        this.onboardingProperties = onboardingProperties;
        this.notificationService = notificationService;
        this.systemSettingsService = systemSettingsService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public StaffOnboardingHandoffResponse createHandoffForAcceptedOffer(Offer offer, User candidateUser) {
        OnboardingHandoff existing = handoffRepository.findByOfferId(offer.getId()).orElse(null);
        if (existing != null) {
            return StaffOnboardingHandoffResponse.from(
                    existing,
                    taskRepository.findAllByHandoffIdOrderByDueDateAscIdAsc(existing.getId())
            );
        }

        User recruiterUser = jobService.resolvePrimaryOwnerUser(offer.getApplication().getJob());
        OnboardingHandoff handoff = new OnboardingHandoff();
        handoff.setOffer(offer);
        handoff.setApplication(offer.getApplication());
        handoff.setCandidate(offer.getApplication().getCandidate());
        handoff.setJob(offer.getApplication().getJob());
        handoff.setHandoffOwnerUser(recruiterUser);
        handoff.setStatus(OnboardingStatus.PENDING);
        handoff.setTargetStartDate(offer.getStartDate());
        handoff.setCandidateWelcomeMessage(
                "Welcome to " + offer.getApplication().getJob().getCompany().getName()
                        + "! Your onboarding checklist for " + offer.getJobTitle() + " is ready."
        );

        OnboardingHandoff saved = handoffRepository.save(handoff);

        for (OnboardingTemplateDto template : systemSettingsService.getOnboardingTemplates()) {
            OnboardingTask task = new OnboardingTask();
            task.setHandoff(saved);
            task.setTitle(template.title());
            task.setDescription(template.description());
            task.setStatus(OnboardingTaskStatus.PENDING);
            String label = template.ownerLabel() != null && !template.ownerLabel().isBlank()
                    ? template.ownerLabel().trim()
                    : "Recruiter";
            task.setOwnerLabel(label);
            if ("Candidate".equalsIgnoreCase(label)) {
                task.setOwnerUser(candidateUser);
            } else if ("Recruiter".equalsIgnoreCase(label)) {
                task.setOwnerUser(recruiterUser);
            }
            task.setDueDate(resolveDefaultDueDate(offer.getStartDate(), template.dueOffsetDays()));
            task.setCandidateVisible(template.candidateVisible());
            taskRepository.save(task);
        }

        notificationService.createNotification(
                recruiterUser,
                NotificationType.ONBOARDING_CREATED,
                "Onboarding handoff created: " + candidateUser.getFullName(),
                "Onboarding handoff started for " + candidateUser.getFullName()
                        + " (" + offer.getJobTitle() + ", start date " + offer.getStartDate() + ").",
                "ONBOARDING",
                saved.getId()
        );
        notificationService.createNotification(
                candidateUser,
                NotificationType.ONBOARDING_CREATED,
                "Welcome! Onboarding checklist ready",
                "Your onboarding handoff for " + offer.getJobTitle()
                        + " at " + offer.getApplication().getJob().getCompany().getName()
                        + " is ready (target start date: " + offer.getStartDate() + ").",
                "ONBOARDING",
                saved.getId()
        );

        auditLogService.record(
                candidateUser,
                "ONBOARDING_HANDOFF_CREATED",
                "ONBOARDING",
                saved.getId(),
                "Created onboarding handoff #" + saved.getId() + " for offer #" + offer.getId()
        );

        return StaffOnboardingHandoffResponse.from(
                saved,
                taskRepository.findAllByHandoffIdOrderByDueDateAscIdAsc(saved.getId())
        );
    }

    @Transactional(readOnly = true)
    public List<InterviewerOption> listStaffOptions() {
        return userRepository.findAllByRoleInAndActiveTrueOrderByFullNameAsc(
                        List.of(Role.RECRUITER, Role.COMPANY_ADMIN, Role.SUPER_ADMIN, Role.ADMIN))
                .stream()
                .map(InterviewerOption::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StaffOnboardingHandoffResponse> listManagedHandoffs(AuthenticatedUser currentUser) {
        List<OnboardingHandoff> list;
        if (currentUser.getRole().isPlatformAdmin()) {
            list = handoffRepository.findAllByOrderByTargetStartDateAscCreatedAtDesc();
        } else if (currentUser.getRole() == Role.COMPANY_ADMIN) {
            Long companyId = jobService.requireOwnedCompany(currentUser.getId()).getId();
            list = handoffRepository.findAllByJobCompanyIdOrderByTargetStartDateAscCreatedAtDesc(companyId);
        } else {
            list = handoffRepository.findAllByJobRecruiterUserIdOrderByTargetStartDateAscCreatedAtDesc(
                    currentUser.getId());
        }
        return list.stream()
                .map(h -> StaffOnboardingHandoffResponse.from(
                        h, taskRepository.findAllByHandoffIdOrderByDueDateAscIdAsc(h.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public StaffOnboardingHandoffResponse getManagedHandoff(Long handoffId, AuthenticatedUser currentUser) {
        OnboardingHandoff handoff = findAuthorizedHandoff(handoffId, currentUser);
        return StaffOnboardingHandoffResponse.from(
                handoff, taskRepository.findAllByHandoffIdOrderByDueDateAscIdAsc(handoff.getId())
        );
    }

    @Transactional
    public StaffOnboardingHandoffResponse updateHandoff(
            Long handoffId,
            UpdateOnboardingHandoffRequest request,
            AuthenticatedUser currentUser
    ) {
        OnboardingHandoff handoff = findAuthorizedHandoff(handoffId, currentUser);
        handoff.setTargetStartDate(request.targetStartDate());
        handoff.setCandidateWelcomeMessage(trimToNull(request.candidateWelcomeMessage()));
        handoff.setSummaryNotes(trimToNull(request.summaryNotes()));

        if (request.handoffOwnerUserId() != null) {
            User owner = userRepository.findById(request.handoffOwnerUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Handoff owner user not found."));
            if (!owner.isActive() || !isRecruitmentStaffRole(owner.getRole())) {
                throw new BadRequestException("Handoff owner must be an active recruiter or administrator.");
            }
            handoff.setHandoffOwnerUser(owner);
        }

        OnboardingHandoff saved = handoffRepository.save(handoff);
        auditLogService.record(
                currentUser,
                "ONBOARDING_HANDOFF_UPDATED",
                "ONBOARDING",
                saved.getId(),
                "Updated onboarding handoff #" + saved.getId() + " (target start " + saved.getTargetStartDate() + ")"
        );
        return StaffOnboardingHandoffResponse.from(
                saved, taskRepository.findAllByHandoffIdOrderByDueDateAscIdAsc(saved.getId())
        );
    }

    @Transactional
    public StaffOnboardingHandoffResponse addTask(
            Long handoffId,
            CreateOnboardingTaskRequest request,
            AuthenticatedUser currentUser
    ) {
        OnboardingHandoff handoff = findAuthorizedHandoff(handoffId, currentUser);
        OnboardingTask task = new OnboardingTask();
        task.setHandoff(handoff);
        task.setTitle(request.title().trim());
        task.setDescription(trimToNull(request.description()));
        task.setStatus(OnboardingTaskStatus.PENDING);
        task.setDueDate(request.dueDate());
        task.setCandidateVisible(request.candidateVisible());

        User assignedOwner = resolveTaskOwner(handoff, request.ownerUserId());
        task.setOwnerUser(assignedOwner);
        String ownerLabel = trimToNull(request.ownerLabel());
        if (ownerLabel == null) {
            ownerLabel = assignedOwner != null ? assignedOwner.getFullName() : "Recruiter";
        }
        task.setOwnerLabel(ownerLabel);
        taskRepository.save(task);
        recomputeHandoffStatus(handoff);
        auditLogService.record(
                currentUser,
                "ONBOARDING_TASK_ADDED",
                "ONBOARDING",
                handoff.getId(),
                "Added onboarding task '" + task.getTitle() + "' to handoff #" + handoff.getId()
        );
        return StaffOnboardingHandoffResponse.from(
                handoff, taskRepository.findAllByHandoffIdOrderByDueDateAscIdAsc(handoff.getId())
        );
    }

    @Transactional
    public StaffOnboardingHandoffResponse updateTask(
            Long handoffId,
            Long taskId,
            UpdateOnboardingTaskRequest request,
            AuthenticatedUser currentUser
    ) {
        OnboardingHandoff handoff = findAuthorizedHandoff(handoffId, currentUser);
        OnboardingTask task = taskRepository.findWithHandoffById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Onboarding task not found."));
        if (!task.getHandoff().getId().equals(handoff.getId())) {
            throw new BadRequestException("Task does not belong to the selected onboarding handoff.");
        }

        User actor = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        task.setStatus(request.status());
        if (request.status() == OnboardingTaskStatus.COMPLETED) {
            if (task.getCompletedAt() == null) {
                task.setCompletedAt(LocalDateTime.now());
            }
            task.setCompletedByUser(actor);
        } else {
            task.setCompletedAt(null);
            task.setCompletedByUser(null);
        }

        if (request.ownerUserId() != null) {
            task.setOwnerUser(resolveTaskOwner(handoff, request.ownerUserId()));
        }
        String label = trimToNull(request.ownerLabel());
        if (label != null) {
            task.setOwnerLabel(label);
        }
        if (request.dueDate() != null) {
            task.setDueDate(request.dueDate());
        }
        if (request.candidateVisible() != null) {
            task.setCandidateVisible(request.candidateVisible());
        }

        taskRepository.save(task);
        recomputeHandoffStatus(handoff);
        auditLogService.record(
                actor,
                "ONBOARDING_TASK_UPDATED",
                "ONBOARDING",
                handoff.getId(),
                "Updated task '" + task.getTitle() + "' status to " + task.getStatus().name()
        );

        return StaffOnboardingHandoffResponse.from(
                handoff, taskRepository.findAllByHandoffIdOrderByDueDateAscIdAsc(handoff.getId())
        );
    }

    @Transactional(readOnly = true)
    public List<CandidateOnboardingResponse> listCandidateOnboarding(Long candidateUserId) {
        return handoffRepository.findAllByCandidateUserIdOrderByTargetStartDateAscCreatedAtDesc(candidateUserId)
                .stream()
                .map(h -> CandidateOnboardingResponse.from(
                        h, taskRepository.findAllByHandoffIdOrderByDueDateAscIdAsc(h.getId())))
                .toList();
    }

    @Transactional
    public CandidateOnboardingResponse updateCandidateTaskStatus(
            Long handoffId,
            Long taskId,
            OnboardingTaskStatus nextStatus,
            Long candidateUserId
    ) {
        OnboardingHandoff handoff = handoffRepository.findWithDetailsById(handoffId)
                .orElseThrow(() -> new ResourceNotFoundException("Onboarding handoff not found."));
        if (!handoff.getCandidate().getUser().getId().equals(candidateUserId)) {
            throw new ForbiddenException("You do not have permission to access this onboarding record.");
        }

        OnboardingTask task = taskRepository.findWithHandoffById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Onboarding task not found."));
        if (!task.getHandoff().getId().equals(handoff.getId())) {
            throw new BadRequestException("Task does not belong to this onboarding record.");
        }
        boolean isCandidateOwned = task.isCandidateVisible()
                && ((task.getOwnerUser() != null && task.getOwnerUser().getId().equals(candidateUserId))
                || "CANDIDATE".equalsIgnoreCase(task.getOwnerLabel().trim()));
        if (!isCandidateOwned) {
            throw new ForbiddenException("Only candidate-assigned onboarding tasks can be updated from the candidate portal.");
        }
        if (nextStatus != OnboardingTaskStatus.PENDING
                && nextStatus != OnboardingTaskStatus.IN_PROGRESS
                && nextStatus != OnboardingTaskStatus.COMPLETED) {
            throw new BadRequestException("Candidates may only set task status to PENDING, IN_PROGRESS, or COMPLETED.");
        }

        User actor = handoff.getCandidate().getUser();
        task.setStatus(nextStatus);
        if (nextStatus == OnboardingTaskStatus.COMPLETED) {
            task.setCompletedAt(LocalDateTime.now());
            task.setCompletedByUser(actor);
        } else {
            task.setCompletedAt(null);
            task.setCompletedByUser(null);
        }
        taskRepository.save(task);
        recomputeHandoffStatus(handoff);

        return CandidateOnboardingResponse.from(
                handoff, taskRepository.findAllByHandoffIdOrderByDueDateAscIdAsc(handoff.getId())
        );
    }

    private void recomputeHandoffStatus(OnboardingHandoff handoff) {
        List<OnboardingTask> tasks = taskRepository.findAllByHandoffIdOrderByDueDateAscIdAsc(handoff.getId());
        if (tasks.isEmpty()) {
            handoff.setStatus(OnboardingStatus.PENDING);
            handoff.setCompletedAt(null);
        } else if (tasks.stream().allMatch(t ->
                t.getStatus() == OnboardingTaskStatus.COMPLETED || t.getStatus() == OnboardingTaskStatus.SKIPPED)) {
            handoff.setStatus(OnboardingStatus.COMPLETED);
            if (handoff.getCompletedAt() == null) {
                handoff.setCompletedAt(LocalDateTime.now());
            }
        } else if (tasks.stream().anyMatch(t -> t.getStatus() != OnboardingTaskStatus.PENDING)) {
            handoff.setStatus(OnboardingStatus.IN_PROGRESS);
            handoff.setCompletedAt(null);
        } else {
            handoff.setStatus(OnboardingStatus.PENDING);
            handoff.setCompletedAt(null);
        }
        handoffRepository.save(handoff);
    }

    private User resolveTaskOwner(OnboardingHandoff handoff, Long ownerUserId) {
        if (ownerUserId == null) {
            return null;
        }
        User owner = userRepository.findById(ownerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Task owner user not found."));
        if (!owner.isActive()) {
            throw new BadRequestException("Selected task owner account is inactive.");
        }
        boolean isCandidate = owner.getId().equals(handoff.getCandidate().getUser().getId());
        boolean isStaff = isRecruitmentStaffRole(owner.getRole());
        if (!isCandidate && !isStaff) {
            throw new BadRequestException("Onboarding task owner must be an active recruiter, admin, or the hired candidate.");
        }
        return owner;
    }

    private OnboardingHandoff findAuthorizedHandoff(Long handoffId, AuthenticatedUser currentUser) {
        OnboardingHandoff handoff = handoffRepository.findWithDetailsById(handoffId)
                .orElseThrow(() -> new ResourceNotFoundException("Onboarding handoff not found."));
        try {
            jobService.findAuthorizedJob(handoff.getJob().getId(), currentUser);
        } catch (ForbiddenException ex) {
            throw new ForbiddenException("You do not have permission to manage this onboarding handoff.");
        }
        return handoff;
    }

    private static boolean isRecruitmentStaffRole(Role role) {
        return role == Role.RECRUITER || role == Role.COMPANY_ADMIN || role.isPlatformAdmin();
    }

    private static LocalDate resolveDefaultDueDate(LocalDate startDate, int offsetDays) {
        LocalDate computed = startDate.minusDays(Math.max(0, offsetDays));
        return computed.isBefore(LocalDate.now()) ? startDate : computed;
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
