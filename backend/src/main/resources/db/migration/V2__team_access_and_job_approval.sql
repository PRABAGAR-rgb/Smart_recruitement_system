-- ============================================================================
-- V2: Company Team Invitations, Interviewer Company Scope, and Job Approval
-- Safe, repeatable MySQL 8.x migration (never drops or overwrites data)
-- ============================================================================

CREATE TABLE IF NOT EXISTS company_invitations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT NOT NULL,
    email VARCHAR(160) NOT NULL,
    full_name VARCHAR(120),
    role VARCHAR(30) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    token VARCHAR(100) NOT NULL,
    invited_by_user_id BIGINT,
    expires_at DATETIME NOT NULL,
    accepted_at DATETIME,
    revoked_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_company_invitations_token UNIQUE (token),
    CONSTRAINT fk_ci_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_ci_invited_by FOREIGN KEY (invited_by_user_id) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_ci_company_status (company_id, status)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS job_approval_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_id BIGINT NOT NULL,
    action VARCHAR(40) NOT NULL,
    from_status VARCHAR(30),
    to_status VARCHAR(30) NOT NULL,
    comment TEXT,
    actor_user_id BIGINT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_jah_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE,
    CONSTRAINT fk_jah_actor FOREIGN KEY (actor_user_id) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_jah_job_created (job_id, created_at DESC)
) ENGINE=InnoDB;

ALTER TABLE jobs
    MODIFY COLUMN status ENUM('DRAFT', 'PENDING_APPROVAL', 'CHANGES_REQUESTED', 'OPEN', 'PAUSED', 'FILLED', 'CLOSED', 'ARCHIVED') NOT NULL DEFAULT 'OPEN';

DROP PROCEDURE IF EXISTS ats_add_column_if_missing;
DELIMITER $$
CREATE PROCEDURE ats_add_column_if_missing(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_definition VARCHAR(255)
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = p_table
          AND column_name = p_column
    ) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_definition);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL ats_add_column_if_missing('interviewers', 'company_id', 'BIGINT NULL');
CALL ats_add_column_if_missing('jobs', 'submitted_for_approval_at', 'DATETIME NULL');
CALL ats_add_column_if_missing('jobs', 'submitted_by_user_id', 'BIGINT NULL');
CALL ats_add_column_if_missing('jobs', 'reviewed_at', 'DATETIME NULL');
CALL ats_add_column_if_missing('jobs', 'reviewed_by_user_id', 'BIGINT NULL');
CALL ats_add_column_if_missing('jobs', 'review_decision', 'VARCHAR(30) NULL');
CALL ats_add_column_if_missing('jobs', 'review_comments', 'TEXT NULL');

DROP PROCEDURE IF EXISTS ats_add_column_if_missing;
