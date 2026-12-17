package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Notification;
import com.ats.recruitment.entity.NotificationType;

import java.time.LocalDateTime;

/**
 * In-app notification item returned to the authenticated recipient.
 */
public record NotificationResponse(
        Long id,
        String title,
        String message,
        NotificationType type,
        boolean read,
        String relatedEntityType,
        Long relatedEntityId,
        LocalDateTime createdAt
) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getType(),
                notification.isRead(),
                notification.getRelatedEntityType(),
                notification.getRelatedEntityId(),
                notification.getCreatedAt()
        );
    }
}
