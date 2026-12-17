package com.ats.recruitment.service;

public enum EmailDeliveryState {
    QUEUED,
    ACCEPTED_BY_PROVIDER,
    DELIVERED,
    BOUNCED,
    DEFERRED,
    FAILED,
    DRY_RUN,
    SKIPPED_NO_EMAIL,
    DEDUPLICATED
}
