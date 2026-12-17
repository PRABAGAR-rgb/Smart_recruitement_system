package com.ats.recruitment.dto.response;

import java.util.List;

/**
 * Notification inbox payload combining unread badge count and notification items.
 */
public record NotificationFeedResponse(
        long unreadCount,
        List<NotificationResponse> notifications
) {
}
