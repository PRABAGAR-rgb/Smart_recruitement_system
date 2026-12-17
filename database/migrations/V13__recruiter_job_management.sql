-- V13: Guided Recruiter/HR job opening fields & extended lifecycle statuses
-- Adds PENDING_APPROVAL and FILLED statuses plus benefits, qualifications,
-- opening_date, screening_questions, and required_documents columns cleanly.

USE smart_ats_db;

ALTER TABLE jobs
    MODIFY COLUMN status ENUM('DRAFT', 'PENDING_APPROVAL', 'OPEN', 'PAUSED', 'FILLED', 'CLOSED', 'ARCHIVED') NOT NULL DEFAULT 'OPEN';

SET @col_benefits := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jobs' AND COLUMN_NAME = 'benefits');
SET @sql_b := IF(@col_benefits = 0, 'ALTER TABLE jobs ADD COLUMN benefits TEXT NULL AFTER responsibilities', 'SELECT 1');
PREPARE sb FROM @sql_b; EXECUTE sb; DEALLOCATE PREPARE sb;

SET @col_qual := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jobs' AND COLUMN_NAME = 'qualifications');
SET @sql_q := IF(@col_qual = 0, 'ALTER TABLE jobs ADD COLUMN qualifications TEXT NULL AFTER educational_qualification', 'SELECT 1');
PREPARE sq FROM @sql_q; EXECUTE sq; DEALLOCATE PREPARE sq;

SET @col_open := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jobs' AND COLUMN_NAME = 'opening_date');
SET @sql_o := IF(@col_open = 0, 'ALTER TABLE jobs ADD COLUMN opening_date DATE NULL AFTER published_at', 'SELECT 1');
PREPARE so FROM @sql_o; EXECUTE so; DEALLOCATE PREPARE so;

SET @col_sq := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jobs' AND COLUMN_NAME = 'screening_questions');
SET @sql_sq := IF(@col_sq = 0, 'ALTER TABLE jobs ADD COLUMN screening_questions TEXT NULL AFTER screening_criteria', 'SELECT 1');
PREPARE ssq FROM @sql_sq; EXECUTE ssq; DEALLOCATE PREPARE ssq;

SET @col_rd := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jobs' AND COLUMN_NAME = 'required_documents');
SET @sql_rd := IF(@col_rd = 0, 'ALTER TABLE jobs ADD COLUMN required_documents VARCHAR(500) NULL AFTER screening_questions', 'SELECT 1');
PREPARE srd FROM @sql_rd; EXECUTE srd; DEALLOCATE PREPARE srd;
