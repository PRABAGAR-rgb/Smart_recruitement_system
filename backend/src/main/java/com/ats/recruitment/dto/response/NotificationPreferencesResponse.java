package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Candidate;

/**
 * Candidate notification preferences view.
 */
public record NotificationPreferencesResponse(
        boolean notifyApplicationUpdates,
        boolean notifyInterviewInvites,
        boolean notifyRecruiterMessages
) {
    public static NotificationPreferencesResponse from(Candidate candidate) {
        return new NotificationPreferencesResponse(
                candidate.isNotifyApplicationUpdates(),
                candidate.isNotifyInterviewInvites(),
                candidate.isNotifyRecruiterMessages()
        );
    }
}
