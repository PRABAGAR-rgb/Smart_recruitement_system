package com.ats.recruitment.service;

import com.ats.recruitment.dto.request.HiringDecisionRequest;
import com.ats.recruitment.dto.response.HiringDecisionResponse;
import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.ApplicationStatusHistory;
import com.ats.recruitment.entity.DecisionType;
import com.ats.recruitment.entity.HiringDecision;
import com.ats.recruitment.entity.NotificationType;
import com.ats.recruitment.entity.Offer;
import com.ats.recruitment.entity.OfferHistory;
import com.ats.recruitment.entity.OfferStatus;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Manages formal hiring decisions (HIRE, REJECT, KEEP_IN_STAGE) with stage validation,
 * private internal reasons, timestamped audit history, and safe offer coordination.
 */
@Service
public class HiringDecisionService {

    private static final Set<String> TERMINAL_STAGES = Set.of("HIRED", "REJECTED");
    private static final Set<String> HIRE_ELIGIBLE_STAGES = Set.of("INTERVIEW", "OFFER");

    private final HiringDecisionRepository decisionRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository statusHistoryRepository;
    private final OfferRepository offerRepository;
    private final OfferHistoryRepository offerHistoryRepository;
    private final UserRepository userRepository;
    private final JobService jobService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public HiringDecisionService(
            HiringDecisionRepository decisionRepository,
            ApplicationRepository applicationRepository,
            ApplicationStatusHistoryRepository statusHistoryRepository,
            OfferRepository offerRepository,
            OfferHistoryRepository offerHistoryRepository,
            UserRepository userRepository,
            JobService jobService,
            NotificationService notificationService,
            AuditLogService auditLogService
    ) {
        this.decisionRepository = decisionRepository;
        this.applicationRepository = applicationRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.offerRepository = offerRepository;
        this.offerHistoryRepository = offerHistoryRepository;
        this.userRepository = userRepository;
        this.jobService = jobService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<HiringDecisionResponse> listDecisions(Long applicationId, AuthenticatedUser currentUser) {
        findAuthorizedApplication(applicationId, currentUser);
        return decisionRepository.findAllByApplicationIdOrderByDecidedAtDesc(applicationId).stream()
                .map(HiringDecisionResponse::from)
                .toList();
    }

    @Transactional
    public HiringDecisionResponse recordDecision(
            Long applicationId,
            HiringDecisionRequest request,
            AuthenticatedUser currentUser
    ) {
        Application application = findAuthorizedApplication(applicationId, currentUser);
        User actor = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        String previousStage = application.getStatus() != null
                ? application.getStatus().trim().toUpperCase(Locale.ROOT)
                : "APPLIED";

        if (TERMINAL_STAGES.contains(previousStage)) {
            throw new BadRequestException(
                    "Application is already finalized in stage " + previousStage + "."
            );
        }

        String internalReason = trimToNull(request.internalReason());
        String resultingStage;

        switch (request.decisionType()) {
            case HIRE -> {
                if (!HIRE_ELIGIBLE_STAGES.contains(previousStage)) {
                    throw new BadRequestException(
                            "Application must be in INTERVIEW or OFFER stage before recording a HIRE decision."
                    );
                }
                if (offerRepository.existsByApplicationIdAndStatusIn(
                        applicationId, List.of(OfferStatus.DRAFT, OfferStatus.SENT))) {
                    throw new BadRequestException(
                            "An active draft or sent offer exists. Wait for candidate response or withdraw the offer before finalizing HIRE directly."
                    );
                }
                resultingStage = "HIRED";
                application.setStatus(resultingStage);
                applicationRepository.save(application);
            }
            case REJECT -> {
                if (offerRepository.existsByApplicationIdAndStatusIn(
                        applicationId, List.of(OfferStatus.ACCEPTED))) {
                    throw new BadRequestException(
                            "Cannot reject an application with an already accepted offer."
                    );
                }
                withdrawOpenOffersOnRejection(application, actor);
                resultingStage = "REJECTED";
                application.setStatus(resultingStage);
                applicationRepository.save(application);
            }
            case KEEP_IN_STAGE -> resultingStage = previousStage;
            default -> throw new BadRequestException("Unsupported hiring decision type.");
        }

        HiringDecision decision = new HiringDecision();
        decision.setApplication(application);
        decision.setDecisionType(request.decisionType());
        decision.setPreviousStage(previousStage);
        decision.setResultingStage(resultingStage);
        decision.setInternalReason(internalReason);
        decision.setDecidedByUser(actor);
        HiringDecision savedDecision = decisionRepository.save(decision);

        ApplicationStatusHistory history = new ApplicationStatusHistory();
        history.setApplication(application);
        history.setFromStatus(previousStage);
        history.setToStatus(resultingStage);
        history.setChangedByUser(actor);
        String decisionPrefix = "Decision: " + request.decisionType().name();
        history.setInternalComment(
                internalReason != null ? decisionPrefix + " — " + internalReason : decisionPrefix
        );
        statusHistoryRepository.save(history);

        if (request.decisionType() == DecisionType.HIRE || request.decisionType() == DecisionType.REJECT) {
            String title = request.decisionType() == DecisionType.HIRE
                    ? "Hiring decision: " + application.getJob().getTitle()
                    : "Application update for " + application.getJob().getTitle();
            String message = request.decisionType() == DecisionType.HIRE
                    ? "Congratulations! Your application status for " + application.getJob().getTitle() + " is now HIRED."
                    : "Your application for " + application.getJob().getTitle() + " has moved to REJECTED.";
            notificationService.createNotification(
                    application.getCandidate().getUser(),
                    NotificationType.APPLICATION_STATUS,
                    title,
                    message,
                    "APPLICATION",
                    application.getId()
            );
        }

        auditLogService.record(
                actor,
                "HIRING_DECISION_RECORDED",
                "HIRING_DECISION",
                savedDecision.getId(),
                "Recorded " + request.decisionType().name() + " decision on application #" + application.getId()
                        + " (" + previousStage + " -> " + resultingStage + ")"
        );

        return HiringDecisionResponse.from(savedDecision);
    }

    private void withdrawOpenOffersOnRejection(Application application, User actor) {
        List<Offer> openOffers = offerRepository.findAllByApplicationIdOrderByCreatedAtDesc(application.getId())
                .stream()
                .filter(offer -> offer.getStatus() == OfferStatus.DRAFT || offer.getStatus() == OfferStatus.SENT)
                .toList();

        for (Offer offer : openOffers) {
            OfferStatus prev = offer.getStatus();
            offer.setStatus(OfferStatus.WITHDRAWN);
            offer.setWithdrawnAt(LocalDateTime.now());
            offer.setUpdatedByUser(actor);
            offerRepository.save(offer);

            OfferHistory history = new OfferHistory();
            history.setOffer(offer);
            history.setFromStatus(prev);
            history.setToStatus(OfferStatus.WITHDRAWN);
            history.setNote("Automatically withdrawn after application rejection decision.");
            history.setChangedByUser(actor);
            offerHistoryRepository.save(history);

            if (prev == OfferStatus.SENT) {
                notificationService.createNotification(
                        application.getCandidate().getUser(),
                        NotificationType.OFFER_WITHDRAWN,
                        "Offer withdrawn: " + offer.getJobTitle(),
                        "The offer for " + offer.getJobTitle() + " at "
                                + application.getJob().getCompany().getName() + " has been withdrawn.",
                        "OFFER",
                        offer.getId()
                );
            }
        }
    }

    private Application findAuthorizedApplication(Long applicationId, AuthenticatedUser currentUser) {
        Application application = applicationRepository.findWithDetailsById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found."));
        try {
            jobService.findAuthorizedJob(application.getJob().getId(), currentUser);
        } catch (ForbiddenException ex) {
            throw new ForbiddenException("You do not have permission to record a decision for this application.");
        }
        return application;
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
