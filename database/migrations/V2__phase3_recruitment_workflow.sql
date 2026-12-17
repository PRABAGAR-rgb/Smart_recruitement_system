-- ============================================================================
-- Phase 3 Safe Migration for Existing smart_ats_db Databases
-- Preserves existing rows while adding job department, ARCHIVED status,
-- configurable application status column, status history, and internal notes.
-- ============================================================================

USE smart_ats_db;

-- 1. Add department column to jobs if it does not exist yet
SET @dept_exists := (
    SELECT COUNT(*)
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'jobs'
      AND COLUMN_NAME = 'department'
);
SET @add_dept_sql := IF(
    @dept_exists = 0,
    'ALTER TABLE jobs ADD COLUMN department VARCHAR(100) NULL AFTER description',
    'SELECT 1'
);
PREPARE stmt_dept FROM @add_dept_sql;
EXECUTE stmt_dept;
DEALLOCATE PREPARE stmt_dept;

-- 2. Extend jobs.status ENUM to include ARCHIVED without altering existing values
ALTER TABLE jobs
    MODIFY COLUMN status ENUM('DRAFT', 'OPEN', 'CLOSED', 'ARCHIVED') NOT NULL DEFAULT 'OPEN';

-- 3. Convert applications.status to VARCHAR(40) to support configurable pipeline stages safely
ALTER TABLE applications
    MODIFY COLUMN status VARCHAR(40) NOT NULL DEFAULT 'APPLIED';

-- 4. Create timestamped application status history table
CREATE TABLE IF NOT EXISTS application_status_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    from_status VARCHAR(40),
    to_status VARCHAR(40) NOT NULL,
    changed_by_user_id BIGINT NOT NULL,
    internal_comment TEXT,
    changed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_history_application FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_app_history_user FOREIGN KEY (changed_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_app_history_app_time (application_id, changed_at DESC)
) ENGINE=InnoDB;

-- 5. Create private internal recruiter/admin notes table
CREATE TABLE IF NOT EXISTS application_notes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    author_user_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_notes_application FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_app_notes_author FOREIGN KEY (author_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_app_notes_app_time (application_id, created_at DESC)
) ENGINE=InnoDB;
