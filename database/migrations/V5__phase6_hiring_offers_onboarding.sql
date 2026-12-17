-- ============================================================================
-- Phase 6 Safe Migration: Hiring Decisions, Offer Management & Onboarding Handoff
-- Preserves all existing Phase 1-5 data.
-- ============================================================================

USE smart_ats_db;

-- 1. Extend notifications.type ENUM for Phase 6 offer and onboarding events
ALTER TABLE notifications
    MODIFY COLUMN type ENUM(
        'APPLICATION_STATUS',
        'INTERVIEW_SCHEDULED',
        'INTERVIEW_UPDATED',
        'INTERVIEW_CANCELLED',
        'NEW_APPLICATION',
        'OFFER_SENT',
        'OFFER_ACCEPTED',
        'OFFER_DECLINED',
        'OFFER_WITHDRAWN',
        'OFFER_EXPIRED',
        'ONBOARDING_CREATED',
        'SYSTEM'
    ) NOT NULL DEFAULT 'SYSTEM';

-- 2. Formal hiring decisions audit table
CREATE TABLE IF NOT EXISTS hiring_decisions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    decision_type ENUM('HIRE', 'REJECT', 'KEEP_IN_STAGE') NOT NULL,
    previous_stage VARCHAR(40) NOT NULL,
    resulting_stage VARCHAR(40) NOT NULL,
    internal_reason TEXT,
    decided_by_user_id BIGINT NOT NULL,
    decided_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_hd_application FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_hd_user FOREIGN KEY (decided_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_hd_app_time (application_id, decided_at DESC)
) ENGINE=InnoDB;

-- 3. Job offers & audit history
CREATE TABLE IF NOT EXISTS offers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    created_by_user_id BIGINT NOT NULL,
    updated_by_user_id BIGINT NOT NULL,
    job_title VARCHAR(160) NOT NULL,
    compensation_amount DECIMAL(14, 2) NOT NULL,
    compensation_currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    compensation_frequency ENUM('ANNUAL', 'MONTHLY', 'HOURLY') NOT NULL DEFAULT 'ANNUAL',
    employment_type ENUM('FULL_TIME', 'PART_TIME', 'INTERNSHIP', 'CONTRACT') NOT NULL DEFAULT 'FULL_TIME',
    work_mode ENUM('ONSITE', 'REMOTE', 'HYBRID') NOT NULL DEFAULT 'ONSITE',
    start_date DATE NOT NULL,
    expiration_date DATE NOT NULL,
    terms TEXT,
    internal_notes TEXT,
    candidate_response_note TEXT,
    status ENUM('DRAFT', 'SENT', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'WITHDRAWN') NOT NULL DEFAULT 'DRAFT',
    sent_at DATETIME,
    responded_at DATETIME,
    withdrawn_at DATETIME,
    expired_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_offers_application FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_offers_created_user FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_offers_updated_user FOREIGN KEY (updated_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_offers_app_status (application_id, status),
    INDEX idx_offers_status_exp (status, expiration_date)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS offer_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    from_status ENUM('DRAFT', 'SENT', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'WITHDRAWN'),
    to_status ENUM('DRAFT', 'SENT', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'WITHDRAWN') NOT NULL,
    note VARCHAR(500),
    changed_by_user_id BIGINT NOT NULL,
    changed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_oh_offer FOREIGN KEY (offer_id) REFERENCES offers(id) ON DELETE CASCADE,
    CONSTRAINT fk_oh_user FOREIGN KEY (changed_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_oh_offer_time (offer_id, changed_at DESC)
) ENGINE=InnoDB;

-- 4. Onboarding handoffs & non-sensitive configurable tasks
CREATE TABLE IF NOT EXISTS onboarding_handoffs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    application_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    handoff_owner_user_id BIGINT,
    status ENUM('PENDING', 'IN_PROGRESS', 'COMPLETED') NOT NULL DEFAULT 'PENDING',
    target_start_date DATE NOT NULL,
    candidate_welcome_message TEXT,
    summary_notes TEXT,
    completed_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_onboarding_offer UNIQUE (offer_id),
    CONSTRAINT fk_onb_offer FOREIGN KEY (offer_id) REFERENCES offers(id) ON DELETE CASCADE,
    CONSTRAINT fk_onb_application FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_onb_candidate FOREIGN KEY (candidate_id) REFERENCES candidates(id) ON DELETE CASCADE,
    CONSTRAINT fk_onb_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE,
    CONSTRAINT fk_onb_owner FOREIGN KEY (handoff_owner_user_id) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_onb_status (status, target_start_date)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS onboarding_tasks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    handoff_id BIGINT NOT NULL,
    title VARCHAR(160) NOT NULL,
    description TEXT,
    status ENUM('PENDING', 'IN_PROGRESS', 'COMPLETED', 'SKIPPED') NOT NULL DEFAULT 'PENDING',
    owner_user_id BIGINT,
    owner_label VARCHAR(100) NOT NULL DEFAULT 'Recruiter',
    due_date DATE,
    completed_at DATETIME,
    completed_by_user_id BIGINT,
    candidate_visible BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_ot_handoff FOREIGN KEY (handoff_id) REFERENCES onboarding_handoffs(id) ON DELETE CASCADE,
    CONSTRAINT fk_ot_owner FOREIGN KEY (owner_user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_ot_completed_by FOREIGN KEY (completed_by_user_id) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_ot_handoff_due (handoff_id, due_date)
) ENGINE=InnoDB;
