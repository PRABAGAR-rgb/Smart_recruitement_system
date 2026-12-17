package com.ats.recruitment.entity;

/**
 * Lifecycle state of a candidate's pending email-change verification request.
 */
public enum EmailChangeStatus {
    PENDING,
    VERIFIED,
    CANCELLED,
    EXPIRED
}
