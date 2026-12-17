-- ============================================================================
-- Phase 5 Safe Migration: Interview Scheduling, Time Zones & Structured Feedback
-- Preserves all existing Phase 1-4 data.
-- ============================================================================

USE smart_ats_db;

-- 1. Extend users.role ENUM to include INTERVIEWER
ALTER TABLE users
    MODIFY COLUMN role ENUM('CANDIDATE', 'RECRUITER', 'ADMIN', 'INTERVIEWER') NOT NULL;

-- 2. Extend notifications.type ENUM for interview updates and cancellations
ALTER TABLE notifications
    MODIFY COLUMN type ENUM(
        'APPLICATION_STATUS',
        'INTERVIEW_SCHEDULED',
        'INTERVIEW_UPDATED',
        'INTERVIEW_CANCELLED',
        'NEW_APPLICATION',
        'SYSTEM'
    ) NOT NULL DEFAULT 'SYSTEM';

-- 3. Evolve interviews table safely
ALTER TABLE interviews
    MODIFY COLUMN scheduled_by_recruiter_id BIGINT NULL,
    MODIFY COLUMN meeting_link_or_location VARCHAR(500) NULL;

SET @i_user_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interviews' AND COLUMN_NAME = 'scheduled_by_user_id'
);
SET @sql_i_user := IF(@i_user_exists = 0, 'ALTER TABLE interviews ADD COLUMN scheduled_by_user_id BIGINT NULL AFTER scheduled_by_recruiter_id', 'SELECT 1');
PREPARE s1 FROM @sql_i_user; EXECUTE s1; DEALLOCATE PREPARE s1;

SET @i_title_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interviews' AND COLUMN_NAME = 'title'
);
SET @sql_i_title := IF(@i_title_exists = 0, "ALTER TABLE interviews ADD COLUMN title VARCHAR(160) NOT NULL DEFAULT 'Interview Round' AFTER scheduled_by_user_id", 'SELECT 1');
PREPARE s2 FROM @sql_i_title; EXECUTE s2; DEALLOCATE PREPARE s2;

SET @i_tz_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interviews' AND COLUMN_NAME = 'time_zone'
);
SET @sql_i_tz := IF(@i_tz_exists = 0, "ALTER TABLE interviews ADD COLUMN time_zone VARCHAR(64) NOT NULL DEFAULT 'UTC' AFTER scheduled_at", 'SELECT 1');
PREPARE s3 FROM @sql_i_tz; EXECUTE s3; DEALLOCATE PREPARE s3;

SET @i_inst_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interviews' AND COLUMN_NAME = 'candidate_instructions'
);
SET @sql_i_inst := IF(@i_inst_exists = 0, 'ALTER TABLE interviews ADD COLUMN candidate_instructions TEXT NULL AFTER meeting_link_or_location', 'SELECT 1');
PREPARE s4 FROM @sql_i_inst; EXECUTE s4; DEALLOCATE PREPARE s4;

SET @i_notes_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interviews' AND COLUMN_NAME = 'internal_notes'
);
SET @sql_i_notes := IF(@i_notes_exists = 0, 'ALTER TABLE interviews ADD COLUMN internal_notes TEXT NULL AFTER candidate_instructions', 'SELECT 1');
PREPARE s5 FROM @sql_i_notes; EXECUTE s5; DEALLOCATE PREPARE s5;

SET @i_cancel_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interviews' AND COLUMN_NAME = 'cancellation_reason'
);
SET @sql_i_cancel := IF(@i_cancel_exists = 0, 'ALTER TABLE interviews ADD COLUMN cancellation_reason VARCHAR(500) NULL AFTER internal_notes', 'SELECT 1');
PREPARE s6 FROM @sql_i_cancel; EXECUTE s6; DEALLOCATE PREPARE s6;

-- 4. Create interview_interviewers, interview_history, and interview_feedback tables
CREATE TABLE IF NOT EXISTS interview_interviewers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    interview_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    assigned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_interview_interviewer UNIQUE (interview_id, user_id),
    CONSTRAINT fk_ii_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_ii_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS interview_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    interview_id BIGINT NOT NULL,
    action VARCHAR(30) NOT NULL,
    previous_scheduled_at DATETIME,
    new_scheduled_at DATETIME,
    previous_time_zone VARCHAR(64),
    new_time_zone VARCHAR(64),
    reason VARCHAR(500),
    changed_by_user_id BIGINT NOT NULL,
    changed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ih_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_ih_user FOREIGN KEY (changed_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_ih_interview_time (interview_id, changed_at DESC)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS interview_feedback (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    interview_id BIGINT NOT NULL,
    interviewer_user_id BIGINT NOT NULL,
    overall_rating INT NOT NULL,
    technical_rating INT,
    communication_rating INT,
    problem_solving_rating INT,
    recommendation ENUM('STRONG_HIRE', 'HIRE', 'HOLD', 'NO_HIRE') NOT NULL,
    strengths TEXT,
    concerns TEXT,
    summary_comments TEXT NOT NULL,
    submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_feedback_interview_user UNIQUE (interview_id, interviewer_user_id),
    CONSTRAINT fk_if_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_if_user FOREIGN KEY (interviewer_user_id) REFERENCES users(id) ON DELETE RESTRICT
) ENGINE=InnoDB;
