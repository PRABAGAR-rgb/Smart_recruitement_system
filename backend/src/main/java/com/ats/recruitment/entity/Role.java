package com.ats.recruitment.entity;

/**
 * Application user roles matching {@code users.role} in {@code database/schema.sql}.
 * Primary hierarchy roles: {@code SUPER_ADMIN}, {@code COMPANY_ADMIN}, {@code RECRUITER}, {@code CANDIDATE}.
 * Legacy {@code ADMIN} (platform admin alias) and {@code INTERVIEWER} are retained for existing data compatibility.
 */
public enum Role {
    CANDIDATE,
    RECRUITER,
    COMPANY_ADMIN,
    SUPER_ADMIN,
    ADMIN,
    INTERVIEWER;

    public boolean isPlatformAdmin() {
        return this == SUPER_ADMIN || this == ADMIN;
    }
}
