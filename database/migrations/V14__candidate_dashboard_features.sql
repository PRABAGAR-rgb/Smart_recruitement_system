-- V14: Candidate Dashboard Features (Saved Jobs, Notification Preferences, Help & Support Tickets)
-- Safe idempotent migration for existing smart_ats_db instances.

USE smart_ats_db;

SET @col_na := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'candidates' AND COLUMN_NAME = 'notify_application_updates');
SET @sql_na := IF(@col_na = 0, 'ALTER TABLE candidates ADD COLUMN notify_application_updates BOOLEAN NOT NULL DEFAULT TRUE', 'SELECT 1');
PREPARE sna FROM @sql_na; EXECUTE sna; DEALLOCATE PREPARE sna;

SET @col_ni := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'candidates' AND COLUMN_NAME = 'notify_interview_invites');
SET @sql_ni := IF(@col_ni = 0, 'ALTER TABLE candidates ADD COLUMN notify_interview_invites BOOLEAN NOT NULL DEFAULT TRUE', 'SELECT 1');
PREPARE sni FROM @sql_ni; EXECUTE sni; DEALLOCATE PREPARE sni;

SET @col_nr := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'candidates' AND COLUMN_NAME = 'notify_recruiter_messages');
SET @sql_nr := IF(@col_nr = 0, 'ALTER TABLE candidates ADD COLUMN notify_recruiter_messages BOOLEAN NOT NULL DEFAULT TRUE', 'SELECT 1');
PREPARE snr FROM @sql_nr; EXECUTE snr; DEALLOCATE PREPARE snr;

CREATE TABLE IF NOT EXISTS saved_jobs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_saved_job UNIQUE (candidate_id, job_id),
    CONSTRAINT fk_saved_job_candidate FOREIGN KEY (candidate_id) REFERENCES candidates(id) ON DELETE CASCADE,
    CONSTRAINT fk_saved_job_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE,
    INDEX idx_saved_jobs_candidate_created (candidate_id, created_at DESC)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS support_tickets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    subject VARCHAR(160) NOT NULL,
    message TEXT NOT NULL,
    related_job_id BIGINT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_support_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_support_job FOREIGN KEY (related_job_id) REFERENCES jobs(id) ON DELETE SET NULL,
    INDEX idx_support_user_created (user_id, created_at DESC)
) ENGINE=InnoDB;
