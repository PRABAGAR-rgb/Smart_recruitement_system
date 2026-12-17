package com.ats.recruitment.service;

import com.ats.recruitment.dto.response.NotificationFeedResponse;
import com.ats.recruitment.dto.response.NotificationResponse;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.Notification;
import com.ats.recruitment.entity.NotificationType;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Manages user-scoped in-app notifications and read-state transitions.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final CandidateRepository candidateRepository;

    public NotificationService(
            NotificationRepository notificationRepository,
            CandidateRepository candidateRepository
    ) {
        this.notificationRepository = notificationRepository;
        this.candidateRepository = candidateRepository;
    }

    @Transactional
    public void createNotification(
            User recipient,
            NotificationType type,
            String title,
            String message,
            String relatedEntityType,
            Long relatedEntityId
    ) {
        if (recipient == null) {
            return;
        }
        try {
            NotificationType resolvedType = type != null ? type : NotificationType.SYSTEM;
            if (!isCandidateNotificationAllowed(recipient, resolvedType)) {
                return;
            }
            String safeTitle = truncate(title, 160);
            String safeMessage = message == null ? "" : message;
            if (relatedEntityType != null && relatedEntityId != null
                    && notificationRepository.existsByUserIdAndTypeAndRelatedEntityTypeAndRelatedEntityIdAndTitleAndMessageAndReadFalse(
                            recipient.getId(), resolvedType, relatedEntityType, relatedEntityId, safeTitle, safeMessage)) {
                return;
            }
            Notification notification = new Notification();
            notification.setUser(recipient);
            notification.setType(resolvedType);
            notification.setTitle(safeTitle);
            notification.setMessage(message);
            notification.setRead(false);
            notification.setRelatedEntityType(relatedEntityType);
            notification.setRelatedEntityId(relatedEntityId);
            notificationRepository.save(notification);
        } catch (Exception ex) {
            // Notification delivery failure must never block core recruitment actions
            log.warn("Failed to persist in-app notification ({})", ex.getClass().getSimpleName());
        }
    }

    @Transactional(readOnly = true)
    public NotificationFeedResponse getFeed(Long userId, boolean unreadOnly) {
        long unreadCount = notificationRepository.countByUserIdAndReadFalse(userId);
        List<Notification> items = unreadOnly
                ? notificationRepository.findAllByUserIdAndReadFalseOrderByCreatedAtDesc(userId)
                : notificationRepository.findAllByUserIdOrderByCreatedAtDesc(userId);

        return new NotificationFeedResponse(
                unreadCount,
                items.stream().map(NotificationResponse::from).toList()
        );
    }

    @Transactional
    public NotificationResponse markAsRead(Long userId, Long notificationId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found."));
        if (!notification.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You do not have permission to update this notification.");
        }
        notification.setRead(true);
        return NotificationResponse.from(notificationRepository.save(notification));
    }

    @Transactional
    public NotificationFeedResponse markAllAsRead(Long userId) {
        List<Notification> unread = notificationRepository.findAllByUserIdAndReadFalseOrderByCreatedAtDesc(userId);
        for (Notification item : unread) {
            item.setRead(true);
        }
        notificationRepository.saveAll(unread);
        return getFeed(userId, false);
    }

    private boolean isCandidateNotificationAllowed(User recipient, NotificationType type) {
        if (recipient.getRole() != Role.CANDIDATE) {
            return true;
        }
        return candidateRepository.findByUserId(recipient.getId())
                .map(candidate -> isEnabledForType(candidate, type))
                .orElse(true);
    }

    private static boolean isEnabledForType(Candidate candidate, NotificationType type) {
        return switch (type) {
            case APPLICATION_STATUS -> candidate.isNotifyApplicationUpdates();
            case INTERVIEW_SCHEDULED, INTERVIEW_UPDATED, INTERVIEW_CANCELLED ->
                    candidate.isNotifyInterviewInvites();
            default -> true;
        };
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) return "";
        return text.length() <= maxLen ? text : text.substring(0, maxLen);
    }
}
