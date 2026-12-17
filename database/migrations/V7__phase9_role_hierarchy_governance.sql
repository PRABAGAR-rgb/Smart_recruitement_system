-- ============================================================================
-- Safe Migration: Four-Tier Role Hierarchy & Platform/Company Governance
-- Adds SUPER_ADMIN & COMPANY_ADMIN roles, company approval/suspension status,
-- company_admins mapping, and job reporting/moderation fields without data loss.
-- ============================================================================

USE smart_ats_db;

-- 1. Extend users.role ENUM to include COMPANY_ADMIN and SUPER_ADMIN
ALTER TABLE users
    MODIFY COLUMN role ENUM('CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN', 'INTERVIEWER') NOT NULL;

-- 2. Extend companies with contact details, approval status, and suspension support
SET @c_email_exists := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'companies' AND COLUMN_NAME = 'contact_email');
SET @sql_c1 := IF(@c_email_exists = 0, 'ALTER TABLE companies ADD COLUMN contact_email VARCHAR(160) NULL AFTER logo_url', 'SELECT 1');
PREPARE sc1 FROM @sql_c1; EXECUTE sc1; DEALLOCATE PREPARE sc1;

SET @c_phone_exists := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'companies' AND COLUMN_NAME = 'contact_phone');
SET @sql_c2 := IF(@c_phone_exists = 0, 'ALTER TABLE companies ADD COLUMN contact_phone VARCHAR(30) NULL AFTER contact_email', 'SELECT 1');
PREPARE sc2 FROM @sql_c2; EXECUTE sc2; DEALLOCATE PREPARE sc2;

SET @c_app_exists := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'companies' AND COLUMN_NAME = 'approval_status');
SET @sql_c3 := IF(@c_app_exists = 0, "ALTER TABLE companies ADD COLUMN approval_status ENUM('PENDING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'APPROVED' AFTER contact_phone", 'SELECT 1');
PREPARE sc3 FROM @sql_c3; EXECUTE sc3; DEALLOCATE PREPARE sc3;

SET @c_act_exists := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'companies' AND COLUMN_NAME = 'active');
SET @sql_c4 := IF(@c_act_exists = 0, 'ALTER TABLE companies ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE AFTER approval_status', 'SELECT 1');
PREPARE sc4 FROM @sql_c4; EXECUTE sc4; DEALLOCATE PREPARE sc4;

SET @c_mod_exists := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'companies' AND COLUMN_NAME = 'moderation_note');
SET @sql_c5 := IF(@c_mod_exists = 0, 'ALTER TABLE companies ADD COLUMN moderation_note VARCHAR(500) NULL AFTER active', 'SELECT 1');
PREPARE sc5 FROM @sql_c5; EXECUTE sc5; DEALLOCATE PREPARE sc5;

SET @c_rev_user := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'companies' AND COLUMN_NAME = 'reviewed_by_user_id');
SET @sql_c6 := IF(@c_rev_user = 0, 'ALTER TABLE companies ADD COLUMN reviewed_by_user_id BIGINT NULL AFTER moderation_note', 'SELECT 1');
PREPARE sc6 FROM @sql_c6; EXECUTE sc6; DEALLOCATE PREPARE sc6;

SET @c_rev_at := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'companies' AND COLUMN_NAME = 'reviewed_at');
SET @sql_c7 := IF(@c_rev_at = 0, 'ALTER TABLE companies ADD COLUMN reviewed_at DATETIME NULL AFTER reviewed_by_user_id', 'SELECT 1');
PREPARE sc7 FROM @sql_c7; EXECUTE sc7; DEALLOCATE PREPARE sc7;

-- 3. Create company_admins profile table
CREATE TABLE IF NOT EXISTS company_admins (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    job_title VARCHAR(120),
    phone VARCHAR(30),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_company_admins_user UNIQUE (user_id),
    CONSTRAINT fk_ca_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_ca_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

-- 4. Extend jobs with reporting & platform moderation fields
SET @j_rep_exists := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jobs' AND COLUMN_NAME = 'reported');
SET @sql_j1 := IF(@j_rep_exists = 0, 'ALTER TABLE jobs ADD COLUMN reported BOOLEAN NOT NULL DEFAULT FALSE AFTER application_deadline', 'SELECT 1');
PREPARE sj1 FROM @sql_j1; EXECUTE sj1; DEALLOCATE PREPARE sj1;

SET @j_rep_reason := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jobs' AND COLUMN_NAME = 'report_reason');
SET @sql_j2 := IF(@j_rep_reason = 0, 'ALTER TABLE jobs ADD COLUMN report_reason VARCHAR(500) NULL AFTER reported', 'SELECT 1');
PREPARE sj2 FROM @sql_j2; EXECUTE sj2; DEALLOCATE PREPARE sj2;

SET @j_rep_at := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jobs' AND COLUMN_NAME = 'reported_at');
SET @sql_j3 := IF(@j_rep_at = 0, 'ALTER TABLE jobs ADD COLUMN reported_at DATETIME NULL AFTER report_reason', 'SELECT 1');
PREPARE sj3 FROM @sql_j3; EXECUTE sj3; DEALLOCATE PREPARE sj3;

SET @j_mod_st := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jobs' AND COLUMN_NAME = 'moderation_status');
SET @sql_j4 := IF(@j_mod_st = 0, "ALTER TABLE jobs ADD COLUMN moderation_status ENUM('CLEAR', 'FLAGGED', 'HIDDEN_BY_ADMIN') NOT NULL DEFAULT 'CLEAR' AFTER reported_at", 'SELECT 1');
PREPARE sj4 FROM @sql_j4; EXECUTE sj4; DEALLOCATE PREPARE sj4;

SET @j_mod_note := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jobs' AND COLUMN_NAME = 'moderation_note');
SET @sql_j5 := IF(@j_mod_note = 0, 'ALTER TABLE jobs ADD COLUMN moderation_note VARCHAR(500) NULL AFTER moderation_status', 'SELECT 1');
PREPARE sj5 FROM @sql_j5; EXECUTE sj5; DEALLOCATE PREPARE sj5;
