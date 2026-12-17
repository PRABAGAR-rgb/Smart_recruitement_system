-- ============================================================================
-- Safe Migration: Interviewer profiles, interview round_type/IN_PROGRESS,
-- and feedback job_knowledge_rating, draft status, and SELECT/REJECT values.
-- ============================================================================

USE smart_ats_db;

CREATE TABLE IF NOT EXISTS interviewers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    phone VARCHAR(30),
    designation VARCHAR(120),
    department VARCHAR(100),
    specialization VARCHAR(255),
    years_of_experience INT DEFAULT 0,
    bio TEXT,
    profile_picture_path VARCHAR(255),
    profile_picture_content_type VARCHAR(80),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_interviewers_user UNIQUE (user_id),
    CONSTRAINT fk_interviewers_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

SET @iv_round_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interviews' AND COLUMN_NAME = 'round_type'
);
SET @sql_iv1 := IF(
    @iv_round_exists = 0,
    "ALTER TABLE interviews ADD COLUMN round_type VARCHAR(40) DEFAULT 'TECHNICAL' AFTER interview_type",
    'SELECT 1'
);
PREPARE siv1 FROM @sql_iv1; EXECUTE siv1; DEALLOCATE PREPARE siv1;

ALTER TABLE interviews
    MODIFY COLUMN status ENUM('SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED', 'RESCHEDULED') NOT NULL DEFAULT 'SCHEDULED';

SET @fb_jk_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview_feedback' AND COLUMN_NAME = 'job_knowledge_rating'
);
SET @sql_fb1 := IF(
    @fb_jk_exists = 0,
    'ALTER TABLE interview_feedback ADD COLUMN job_knowledge_rating INT NULL AFTER problem_solving_rating',
    'SELECT 1'
);
PREPARE sfb1 FROM @sql_fb1; EXECUTE sfb1; DEALLOCATE PREPARE sfb1;

SET @fb_status_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview_feedback' AND COLUMN_NAME = 'status'
);
SET @sql_fb2 := IF(
    @fb_status_exists = 0,
    "ALTER TABLE interview_feedback ADD COLUMN status ENUM('DRAFT', 'SUBMITTED') NOT NULL DEFAULT 'SUBMITTED' AFTER recommendation",
    'SELECT 1'
);
PREPARE sfb2 FROM @sql_fb2; EXECUTE sfb2; DEALLOCATE PREPARE sfb2;

ALTER TABLE interview_feedback
    MODIFY COLUMN recommendation ENUM('STRONG_HIRE', 'HIRE', 'SELECT', 'HOLD', 'REJECT', 'NO_HIRE') NULL,
    MODIFY COLUMN summary_comments TEXT NULL;
