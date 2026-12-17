package com.ats.recruitment.service;

import com.ats.recruitment.dto.request.CreateOfferRequest;
import com.ats.recruitment.dto.request.OfferActionRequest;
import com.ats.recruitment.dto.request.UpdateOfferRequest;
import com.ats.recruitment.dto.response.CandidateOfferResponse;
import com.ats.recruitment.dto.response.StaffOfferResponse;
import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.ApplicationStatusHistory;
import com.ats.recruitment.entity.HiringDecision;
import com.ats.recruitment.entity.DecisionType;
import com.ats.recruitment.entity.NotificationType;
import com.ats.recruitment.entity.Offer;
import com.ats.recruitment.entity.OfferHistory;
import com.ats.recruitment.entity.OfferStatus;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ConflictException;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.ApplicationStatusHistoryRepository;
import com.ats.recruitment.repository.HiringDecisionRepository;
import com.ats.recruitment.repository.OfferHistoryRepository;
import com.ats.recruitment.repository.OfferRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Manages candidate offers, state transitions, date/compensation validation,
 * audit history, in-app notifications, and onboarding handoff triggers.
 */
@Service
public class OfferService {

    private static final Set<String> OFFER_ELIGIBLE_STAGES = Set.of("SCREENING", "INTERVIEW", "OFFER");
    private static final List<OfferStatus> CANDIDATE_VISIBLE_STATUSES = List.of(
            OfferStatus.SENT,
            OfferStatus.ACCEPTED,
            OfferStatus.DECLINED,
            OfferStatus.EXPIRED,
            OfferStatus.WITHDRAWN
    );

    private final OfferRepository offerRepository;
    private final OfferHistoryRepository offerHistoryRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository applicationHistoryRepository;
    private final HiringDecisionRepository hiringDecisionRepository;
    private final UserRepository userRepository;
    private final JobService jobService;
    private final NotificationService notificationService;
    private final OnboardingService onboardingService;
    private final AuditLogService auditLogService;
    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;

    public OfferService(
            OfferRepository offerRepository,
            OfferHistoryRepository offerHistoryRepository,
            ApplicationRepository applicationRepository,
            ApplicationStatusHistoryRepository applicationHistoryRepository,
            HiringDecisionRepository hiringDecisionRepository,
            UserRepository userRepository,
            JobService jobService,
            NotificationService notificationService,
            OnboardingService onboardingService,
            AuditLogService auditLogService,
            EmailService emailService,
            EmailTemplateService emailTemplateService
    ) {
        this.offerRepository = offerRepository;
        this.offerHistoryRepository = offerHistoryRepository;
        this.applicationRepository = applicationRepository;
        this.applicationHistoryRepository = applicationHistoryRepository;
        this.hiringDecisionRepository = hiringDecisionRepository;
        this.userRepository = userRepository;
        this.jobService = jobService;
        this.notificationService = notificationService;
        this.onboardingService = onboardingService;
        this.auditLogService = auditLogService;
        this.emailService = emailService;
        this.emailTemplateService = emailTemplateService;
    }

    @Transactional
    public StaffOfferResponse createOffer(CreateOfferRequest request, AuthenticatedUser currentUser) {
        Application application = findAuthorizedApplication(request.applicationId(), currentUser);
        String currentStage = application.getStatus() != null
                ? application.getStatus().trim().toUpperCase(Locale.ROOT)
                : "APPLIED";

        if (!OFFER_ELIGIBLE_STAGES.contains(currentStage)) {
            throw new BadRequestException(
                    "Offers can only be created when application status is SCREENING, INTERVIEW, or OFFER."
            );
        }
        if (offerRepository.existsByApplicationIdAndStatusIn(
                application.getId(), List.of(OfferStatus.DRAFT, OfferStatus.SENT, OfferStatus.ACCEPTED))) {
            throw new ConflictException(
                    "An active draft, sent, or accepted offer already exists for this application."
            );
        }

        validateOfferTermsAndDates(request.compensationAmount(), request.startDate(), request.expirationDate());

        User actor = loadActor(currentUser.getId());

        Offer offer = new Offer();
        offer.setApplication(application);
        offer.setCreatedByUser(actor);
        offer.setUpdatedByUser(actor);
        offer.setJobTitle(request.jobTitle().trim());
        offer.setCompensationAmount(request.compensationAmount());
        offer.setCompensationCurrency(request.compensationCurrency().trim().toUpperCase(Locale.ROOT));
        offer.setCompensationFrequency(request.compensationFrequency());
        offer.setEmploymentType(request.employmentType());
        offer.setWorkMode(request.workMode() != null ? request.workMode() : application.getJob().getWorkMode());
        offer.setStartDate(request.startDate());
        offer.setExpirationDate(request.expirationDate());
        offer.setTerms(trimToNull(request.terms()));
        offer.setInternalNotes(trimToNull(request.internalNotes()));
        offer.setStatus(OfferStatus.DRAFT);

        Offer saved = offerRepository.save(offer);
        recordOfferHistory(saved, null, OfferStatus.DRAFT, "Offer draft created.", actor);

        if (request.sendImmediately()) {
            return transitionToSent(saved, actor, "Offer created and sent immediately.");
        }

        return StaffOfferResponse.from(
                saved, offerHistoryRepository.findAllByOfferIdOrderByChangedAtDesc(saved.getId())
        );
    }

    @Transactional
    public StaffOfferResponse updateDraftOffer(
            Long offerId,
            UpdateOfferRequest request,
            AuthenticatedUser currentUser
    ) {
        Offer offer = findAuthorizedOffer(offerId, currentUser);
        if (offer.getStatus() != OfferStatus.DRAFT) {
            throw new BadRequestException("Only DRAFT offers can be edited. Withdraw a SENT offer to issue a revision.");
        }
        validateOfferTermsAndDates(request.compensationAmount(), request.startDate(), request.expirationDate());

        User actor = loadActor(currentUser.getId());
        offer.setJobTitle(request.jobTitle().trim());
        offer.setCompensationAmount(request.compensationAmount());
        offer.setCompensationCurrency(request.compensationCurrency().trim().toUpperCase(Locale.ROOT));
        offer.setCompensationFrequency(request.compensationFrequency());
        offer.setEmploymentType(request.employmentType());
        if (request.workMode() != null) {
            offer.setWorkMode(request.workMode());
        }
        offer.setStartDate(request.startDate());
        offer.setExpirationDate(request.expirationDate());
        offer.setTerms(trimToNull(request.terms()));
        offer.setInternalNotes(trimToNull(request.internalNotes()));
        offer.setUpdatedByUser(actor);

        Offer saved = offerRepository.save(offer);
        recordOfferHistory(saved, OfferStatus.DRAFT, OfferStatus.DRAFT, "Draft offer updated.", actor);

        return StaffOfferResponse.from(
                saved, offerHistoryRepository.findAllByOfferIdOrderByChangedAtDesc(saved.getId())
        );
    }

    @Transactional
    public StaffOfferResponse sendOffer(
            Long offerId,
            OfferActionRequest request,
            AuthenticatedUser currentUser
    ) {
        Offer offer = findAuthorizedOffer(offerId, currentUser);
        if (offer.getStatus() != OfferStatus.DRAFT) {
            throw new BadRequestException("Only DRAFT offers can be sent.");
        }
        validateOfferTermsAndDates(offer.getCompensationAmount(), offer.getStartDate(), offer.getExpirationDate());

        String stage = offer.getApplication().getStatus() != null
                ? offer.getApplication().getStatus().trim().toUpperCase(Locale.ROOT)
                : "";
        if (!OFFER_ELIGIBLE_STAGES.contains(stage)) {
            throw new BadRequestException("Application is no longer in an offer-eligible stage (" + stage + ").");
        }

        User actor = loadActor(currentUser.getId());
        String note = request != null ? trimToNull(request.note()) : null;
        return transitionToSent(offer, actor, note != null ? note : "Offer sent to candidate.");
    }

    @Transactional
    public StaffOfferResponse withdrawOffer(
            Long offerId,
            OfferActionRequest request,
            AuthenticatedUser currentUser
    ) {
        Offer offer = findAuthorizedOffer(offerId, currentUser);
        OfferStatus previous = offer.getStatus();
        if (previous != OfferStatus.DRAFT && previous != OfferStatus.SENT) {
            throw new BadRequestException("Only DRAFT or SENT offers can be withdrawn.");
        }

        User actor = loadActor(currentUser.getId());
        offer.setStatus(OfferStatus.WITHDRAWN);
        offer.setWithdrawnAt(LocalDateTime.now());
        offer.setUpdatedByUser(actor);
        Offer saved = offerRepository.save(offer);

        String note = request != null ? trimToNull(request.note()) : null;
        recordOfferHistory(
                saved, previous, OfferStatus.WITHDRAWN,
                note != null ? note : "Offer withdrawn by staff.", actor
        );

        if (previous == OfferStatus.SENT) {
            notifyOfferParties(
                    saved,
                    NotificationType.OFFER_WITHDRAWN,
                    "Offer withdrawn: " + saved.getJobTitle(),
                    "The offer for " + saved.getJobTitle() + " at "
                            + saved.getApplication().getJob().getCompany().getName() + " has been withdrawn."
            );
        }

        return StaffOfferResponse.from(
                saved, offerHistoryRepository.findAllByOfferIdOrderByChangedAtDesc(saved.getId())
        );
    }

    @Transactional
    public StaffOfferResponse expireOffer(
            Long offerId,
            OfferActionRequest request,
            AuthenticatedUser currentUser
    ) {
        Offer offer = findAuthorizedOffer(offerId, currentUser);
        if (offer.getStatus() != OfferStatus.SENT) {
            throw new BadRequestException("Only SENT offers can be marked as expired.");
        }

        User actor = loadActor(currentUser.getId());
        String note = request != null ? trimToNull(request.note()) : null;
        Offer saved = markExpiredInternal(
                offer, actor, note != null ? note : "Offer marked as expired by staff."
        );
        return StaffOfferResponse.from(
                saved, offerHistoryRepository.findAllByOfferIdOrderByChangedAtDesc(saved.getId())
        );
    }

    @Transactional
    public List<StaffOfferResponse> listManagedOffers(AuthenticatedUser currentUser) {
        syncExpiredOffers();
        List<Offer> offers;
        if (currentUser.getRole().isPlatformAdmin()) {
            offers = offerRepository.findAllByOrderByCreatedAtDesc();
        } else if (currentUser.getRole() == Role.COMPANY_ADMIN) {
            Long companyId = jobService.requireOwnedCompany(currentUser.getId()).getId();
            offers = offerRepository.findAllByApplicationJobCompanyIdOrderByCreatedAtDesc(companyId);
        } else {
            offers = offerRepository.findAllByApplicationJobRecruiterUserIdOrderByCreatedAtDesc(currentUser.getId());
        }
        return offers.stream()
                .map(o -> StaffOfferResponse.from(
                        o, offerHistoryRepository.findAllByOfferIdOrderByChangedAtDesc(o.getId())))
                .toList();
    }

    @Transactional
    public List<StaffOfferResponse> listApplicationOffers(Long applicationId, AuthenticatedUser currentUser) {
        syncExpiredOffers();
        findAuthorizedApplication(applicationId, currentUser);
        return offerRepository.findAllByApplicationIdOrderByCreatedAtDesc(applicationId).stream()
                .map(o -> StaffOfferResponse.from(
                        o, offerHistoryRepository.findAllByOfferIdOrderByChangedAtDesc(o.getId())))
                .toList();
    }

    @Transactional
    public StaffOfferResponse getManagedOffer(Long offerId, AuthenticatedUser currentUser) {
        syncExpiredOffers();
        Offer offer = findAuthorizedOffer(offerId, currentUser);
        return StaffOfferResponse.from(
                offer, offerHistoryRepository.findAllByOfferIdOrderByChangedAtDesc(offer.getId())
        );
    }

    @Transactional
    public List<CandidateOfferResponse> listCandidateOffers(Long candidateUserId) {
        syncExpiredOffers();
        return offerRepository.findAllByApplicationCandidateUserIdAndStatusInOrderByCreatedAtDesc(
                        candidateUserId, CANDIDATE_VISIBLE_STATUSES)
                .stream()
                .map(CandidateOfferResponse::from)
                .toList();
    }

    @Transactional
    public CandidateOfferResponse getCandidateOffer(Long offerId, Long candidateUserId) {
        syncExpiredOffers();
        Offer offer = findCandidateAuthorizedOffer(offerId, candidateUserId);
        if (offer.getStatus() == OfferStatus.DRAFT) {
            throw new ForbiddenException("Draft offers are not visible until sent.");
        }
        return CandidateOfferResponse.from(offer);
    }

    @Transactional
    public CandidateOfferResponse acceptOffer(Long offerId, OfferActionRequest request, Long candidateUserId) {
        Offer offer = findCandidateAuthorizedOffer(offerId, candidateUserId);
        if (offer.getStatus() != OfferStatus.SENT) {
            throw new BadRequestException("Only SENT offers can be accepted (current status: " + offer.getStatus() + ").");
        }
        if (offer.getExpirationDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("This offer has passed its expiration date and can no longer be accepted.");
        }

        Application application = offer.getApplication();
        String previousAppStage = application.getStatus() != null
                ? application.getStatus().trim().toUpperCase(Locale.ROOT)
                : "OFFER";
        if ("HIRED".equals(previousAppStage) || "REJECTED".equals(previousAppStage)) {
            throw new BadRequestException("Application is already finalized in stage " + previousAppStage + ".");
        }

        User candidateUser = application.getCandidate().getUser();
        offer.setStatus(OfferStatus.ACCEPTED);
        offer.setRespondedAt(LocalDateTime.now());
        offer.setCandidateResponseNote(request != null ? trimToNull(request.note()) : null);
        offer.setUpdatedByUser(candidateUser);
        Offer saved = offerRepository.save(offer);

        recordOfferHistory(saved, OfferStatus.SENT, OfferStatus.ACCEPTED, "Offer accepted by candidate.", candidateUser);

        if (!"HIRED".equals(previousAppStage)) {
            application.setStatus("HIRED");
            applicationRepository.save(application);

            ApplicationStatusHistory appHistory = new ApplicationStatusHistory();
            appHistory.setApplication(application);
            appHistory.setFromStatus(previousAppStage);
            appHistory.setToStatus("HIRED");
            appHistory.setChangedByUser(candidateUser);
            appHistory.setInternalComment("Candidate accepted offer #" + saved.getId() + ".");
            applicationHistoryRepository.save(appHistory);
        }

        HiringDecision hireDecision = new HiringDecision();
        hireDecision.setApplication(application);
        hireDecision.setDecisionType(DecisionType.HIRE);
        hireDecision.setPreviousStage(previousAppStage);
        hireDecision.setResultingStage("HIRED");
        hireDecision.setInternalReason("Candidate accepted formal offer #" + saved.getId() + ".");
        hireDecision.setDecidedByUser(candidateUser);
        hiringDecisionRepository.save(hireDecision);

        notifyOfferParties(
                saved,
                NotificationType.OFFER_ACCEPTED,
                "Offer accepted: " + saved.getJobTitle(),
                candidateUser.getFullName() + " accepted the offer for " + saved.getJobTitle()
                        + " at " + application.getJob().getCompany().getName() + "."
        );

        onboardingService.createHandoffForAcceptedOffer(saved, candidateUser);
        return CandidateOfferResponse.from(saved);
    }

    @Transactional
    public CandidateOfferResponse declineOffer(Long offerId, OfferActionRequest request, Long candidateUserId) {
        Offer offer = findCandidateAuthorizedOffer(offerId, candidateUserId);
        if (offer.getStatus() != OfferStatus.SENT) {
            throw new BadRequestException("Only SENT offers can be declined (current status: " + offer.getStatus() + ").");
        }
        if (offer.getExpirationDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("This offer has already expired.");
        }

        User candidateUser = offer.getApplication().getCandidate().getUser();
        String responseNote = request != null ? trimToNull(request.note()) : null;
        offer.setStatus(OfferStatus.DECLINED);
        offer.setRespondedAt(LocalDateTime.now());
        offer.setCandidateResponseNote(responseNote);
        offer.setUpdatedByUser(candidateUser);
        Offer saved = offerRepository.save(offer);

        recordOfferHistory(
                saved, OfferStatus.SENT, OfferStatus.DECLINED,
                responseNote != null ? "Declined: " + responseNote : "Offer declined by candidate.",
                candidateUser
        );

        notifyOfferParties(
                saved,
                NotificationType.OFFER_DECLINED,
                "Offer declined: " + saved.getJobTitle(),
                candidateUser.getFullName() + " declined the offer for " + saved.getJobTitle() + "."
        );

        return CandidateOfferResponse.from(saved);
    }

    private void syncExpiredOffers() {
        List<Offer> overdue = offerRepository.findAllByStatusAndExpirationDateBefore(
                OfferStatus.SENT, LocalDate.now()
        );
        for (Offer offer : overdue) {
            markExpiredInternal(
                    offer,
                    offer.getUpdatedByUser(),
                    "Offer expired automatically after expiration date (" + offer.getExpirationDate() + ")."
            );
        }
    }

    private StaffOfferResponse transitionToSent(Offer offer, User actor, String historyNote) {
        OfferStatus previous = offer.getStatus();
        offer.setStatus(OfferStatus.SENT);
        offer.setSentAt(LocalDateTime.now());
        offer.setUpdatedByUser(actor);
        Offer saved = offerRepository.save(offer);

        Application application = saved.getApplication();
        String prevStage = application.getStatus() != null
                ? application.getStatus().trim().toUpperCase(Locale.ROOT)
                : "INTERVIEW";
        if (!"OFFER".equals(prevStage)) {
            application.setStatus("OFFER");
            applicationRepository.save(application);

            ApplicationStatusHistory appHistory = new ApplicationStatusHistory();
            appHistory.setApplication(application);
            appHistory.setFromStatus(prevStage);
            appHistory.setToStatus("OFFER");
            appHistory.setChangedByUser(actor);
            appHistory.setInternalComment("Moved to OFFER upon sending offer #" + saved.getId() + ".");
            applicationHistoryRepository.save(appHistory);
        }

        recordOfferHistory(saved, previous, OfferStatus.SENT, historyNote, actor);

        notifyOfferParties(
                saved,
                NotificationType.OFFER_SENT,
                "Job offer sent: " + saved.getJobTitle(),
                "Offer for " + saved.getJobTitle() + " at "
                        + application.getJob().getCompany().getName()
                        + " (" + saved.getCompensationCurrency() + " " + saved.getCompensationAmount()
                        + " " + saved.getCompensationFrequency()
                        + ", expires " + saved.getExpirationDate() + ")."
        );

        return StaffOfferResponse.from(
                saved, offerHistoryRepository.findAllByOfferIdOrderByChangedAtDesc(saved.getId())
        );
    }

    private Offer markExpiredInternal(Offer offer, User actor, String note) {
        OfferStatus previous = offer.getStatus();
        offer.setStatus(OfferStatus.EXPIRED);
        offer.setExpiredAt(LocalDateTime.now());
        offer.setUpdatedByUser(actor);
        Offer saved = offerRepository.save(offer);

        recordOfferHistory(saved, previous, OfferStatus.EXPIRED, note, actor);
        notifyOfferParties(
                saved,
                NotificationType.OFFER_EXPIRED,
                "Offer expired: " + saved.getJobTitle(),
                "The job offer for " + saved.getJobTitle() + " at "
                        + saved.getApplication().getJob().getCompany().getName() + " has expired."
        );
        return saved;
    }

    private void notifyOfferParties(
            Offer offer,
            NotificationType type,
            String title,
            String message
    ) {
        User candidateUser = offer.getApplication().getCandidate().getUser();
        User recruiterUser = jobService.resolvePrimaryOwnerUser(offer.getApplication().getJob());

        notificationService.createNotification(
                candidateUser, type, title, message, "OFFER", offer.getId()
        );
        try {
            emailService.sendEmailAsync(
                    candidateUser.getEmail(),
                    emailTemplateService.offerUpdate(
                            candidateUser.getFullName(),
                            title,
                            offer.getApplication().getJob().getTitle(),
                            offer.getApplication().getJob().getCompany().getName(),
                            message,
                            emailService.getFrontendBaseUrl() + "/candidate/applications"
                    ),
                    "offer-" + type.name() + "-" + offer.getId()
            );
        } catch (Exception ignored) {
            // Email failure must never roll back offer updates
        }
        if (recruiterUser != null) {
            notificationService.createNotification(
                    recruiterUser, type, title, message, "OFFER", offer.getId()
            );
            try {
                emailService.sendEmailAsync(
                        recruiterUser.getEmail(),
                        emailTemplateService.offerUpdate(
                                recruiterUser.getFullName(),
                                title,
                                offer.getApplication().getJob().getTitle(),
                                offer.getApplication().getJob().getCompany().getName(),
                                message,
                                emailService.getFrontendBaseUrl() + "/manage/offers"
                        ),
                        "offer-" + type.name() + "-" + offer.getId()
                );
            } catch (Exception ignored) {
                // Email failure must never roll back offer updates
            }
        }
    }

    private void recordOfferHistory(
            Offer offer,
            OfferStatus fromStatus,
            OfferStatus toStatus,
            String note,
            User actor
    ) {
        OfferHistory history = new OfferHistory();
        history.setOffer(offer);
        history.setFromStatus(fromStatus);
        history.setToStatus(toStatus);
        history.setNote(note);
        history.setChangedByUser(actor);
        offerHistoryRepository.save(history);

        String actionName = fromStatus == null && toStatus == OfferStatus.DRAFT
                ? "OFFER_DRAFT_CREATED"
                : (fromStatus == OfferStatus.DRAFT && toStatus == OfferStatus.DRAFT
                ? "OFFER_DRAFT_UPDATED"
                : "OFFER_" + toStatus.name());
        auditLogService.record(
                actor,
                actionName,
                "OFFER",
                offer.getId(),
                "Offer #" + offer.getId() + " (" + offer.getJobTitle() + ") -> " + toStatus.name()
        );
    }

    private static void validateOfferTermsAndDates(
            BigDecimal amount,
            LocalDate startDate,
            LocalDate expirationDate
    ) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Compensation amount must be greater than zero.");
        }
        LocalDate today = LocalDate.now();
        if (expirationDate.isBefore(today)) {
            throw new BadRequestException("Offer expiration date cannot be in the past.");
        }
        if (startDate.isBefore(today)) {
            throw new BadRequestException("Offer start date cannot be in the past.");
        }
        if (expirationDate.isAfter(startDate)) {
            throw new BadRequestException("Offer expiration date cannot be after the start date.");
        }
    }

    private Application findAuthorizedApplication(Long applicationId, AuthenticatedUser currentUser) {
        Application application = applicationRepository.findWithDetailsById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found."));
        try {
            jobService.findAuthorizedJob(application.getJob().getId(), currentUser);
        } catch (ForbiddenException ex) {
            throw new ForbiddenException("You do not have permission to manage offers for this application.");
        }
        return application;
    }

    private Offer findAuthorizedOffer(Long offerId, AuthenticatedUser currentUser) {
        Offer offer = offerRepository.findWithDetailsById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("Offer not found."));
        try {
            jobService.findAuthorizedJob(offer.getApplication().getJob().getId(), currentUser);
        } catch (ForbiddenException ex) {
            throw new ForbiddenException("You do not have permission to access this offer.");
        }
        return offer;
    }

    private Offer findCandidateAuthorizedOffer(Long offerId, Long candidateUserId) {
        Offer offer = offerRepository.findWithDetailsById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("Offer not found."));
        if (!offer.getApplication().getCandidate().getUser().getId().equals(candidateUserId)) {
            throw new ForbiddenException("You do not have permission to view or respond to this offer.");
        }
        return offer;
    }

    private User loadActor(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
