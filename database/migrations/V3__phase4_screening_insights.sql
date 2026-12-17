-- ============================================================================
-- Phase 4 Safe Migration: Resume Screening, Candidate Matching & Notifications
-- Preserves all existing Phase 1-3 data.
-- ============================================================================

USE smart_ats_db;

-- 1. Add education & certifications fields to candidates
SET @cand_edu_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'candidates' AND COLUMN_NAME = 'education'
);
SET @sql_cand_edu := IF(@cand_edu_exists = 0, 'ALTER TABLE candidates ADD COLUMN education TEXT NULL AFTER years_of_experience', 'SELECT 1');
PREPARE s1 FROM @sql_cand_edu; EXECUTE s1; DEALLOCATE PREPARE s1;

SET @cand_cert_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'candidates' AND COLUMN_NAME = 'certifications'
);
SET @sql_cand_cert := IF(@cand_cert_exists = 0, 'ALTER TABLE candidates ADD COLUMN certifications TEXT NULL AFTER education', 'SELECT 1');
PREPARE s2 FROM @sql_cand_cert; EXECUTE s2; DEALLOCATE PREPARE s2;

-- 2. Add structured parsing metadata columns to resumes
SET @res_status_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resumes' AND COLUMN_NAME = 'parse_status'
);
SET @sql_res_status := IF(@res_status_exists = 0, "ALTER TABLE resumes ADD COLUMN parse_status VARCHAR(20) NOT NULL DEFAULT 'PENDING' AFTER extracted_text", 'SELECT 1');
PREPARE s3 FROM @sql_res_status; EXECUTE s3; DEALLOCATE PREPARE s3;

SET @res_msg_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resumes' AND COLUMN_NAME = 'parse_message'
);
SET @sql_res_msg := IF(@res_msg_exists = 0, 'ALTER TABLE resumes ADD COLUMN parse_message VARCHAR(500) NULL AFTER parse_status', 'SELECT 1');
PREPARE s4 FROM @sql_res_msg; EXECUTE s4; DEALLOCATE PREPARE s4;

SET @res_skills_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resumes' AND COLUMN_NAME = 'parsed_skills'
);
SET @sql_res_skills := IF(@res_skills_exists = 0, 'ALTER TABLE resumes ADD COLUMN parsed_skills TEXT NULL AFTER parse_message', 'SELECT 1');
PREPARE s5 FROM @sql_res_skills; EXECUTE s5; DEALLOCATE PREPARE s5;

SET @res_exp_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resumes' AND COLUMN_NAME = 'detected_experience_years'
);
SET @sql_res_exp := IF(@res_exp_exists = 0, 'ALTER TABLE resumes ADD COLUMN detected_experience_years INT NULL AFTER parsed_skills', 'SELECT 1');
PREPARE s6 FROM @sql_res_exp; EXECUTE s6; DEALLOCATE PREPARE s6;

SET @res_edu_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resumes' AND COLUMN_NAME = 'parsed_education'
);
SET @sql_res_edu := IF(@res_edu_exists = 0, 'ALTER TABLE resumes ADD COLUMN parsed_education TEXT NULL AFTER detected_experience_years', 'SELECT 1');
PREPARE s7 FROM @sql_res_edu; EXECUTE s7; DEALLOCATE PREPARE s7;

SET @res_cert_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resumes' AND COLUMN_NAME = 'parsed_certifications'
);
SET @sql_res_cert := IF(@res_cert_exists = 0, 'ALTER TABLE resumes ADD COLUMN parsed_certifications TEXT NULL AFTER parsed_education', 'SELECT 1');
PREPARE s8 FROM @sql_res_cert; EXECUTE s8; DEALLOCATE PREPARE s8;

SET @res_at_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resumes' AND COLUMN_NAME = 'parsed_at'
);
SET @sql_res_at := IF(@res_at_exists = 0, 'ALTER TABLE resumes ADD COLUMN parsed_at DATETIME NULL AFTER parsed_certifications', 'SELECT 1');
PREPARE s9 FROM @sql_res_at; EXECUTE s9; DEALLOCATE PREPARE s9;

-- 3. Add match_explanation to applications
SET @app_exp_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'applications' AND COLUMN_NAME = 'match_explanation'
);
SET @sql_app_exp := IF(@app_exp_exists = 0, 'ALTER TABLE applications ADD COLUMN match_explanation TEXT NULL AFTER missing_skills_snapshot', 'SELECT 1');
PREPARE s10 FROM @sql_app_exp; EXECUTE s10; DEALLOCATE PREPARE s10;

-- 4. Ensure candidate_skills and notifications tables exist
CREATE TABLE IF NOT EXISTS candidate_skills (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    source ENUM('MANUAL', 'RESUME_PARSED') NOT NULL DEFAULT 'MANUAL',
    proficiency_level VARCHAR(40),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_candidate_skills_pair UNIQUE (candidate_id, skill_id),
    CONSTRAINT fk_candidate_skills_candidate FOREIGN KEY (candidate_id) REFERENCES candidates(id) ON DELETE CASCADE,
    CONSTRAINT fk_candidate_skills_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(160) NOT NULL,
    message TEXT NOT NULL,
    type ENUM('APPLICATION_STATUS', 'INTERVIEW_SCHEDULED', 'NEW_APPLICATION', 'SYSTEM') NOT NULL DEFAULT 'SYSTEM',
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    related_entity_type VARCHAR(50),
    related_entity_id BIGINT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_notifications_user_read (user_id, is_read, created_at DESC)
) ENGINE=InnoDB;
