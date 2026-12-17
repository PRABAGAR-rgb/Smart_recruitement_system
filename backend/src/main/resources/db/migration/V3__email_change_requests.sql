-- ============================================================================
-- V3: Candidate Email Change Verification Requests
-- Safe, idempotent migration (never drops or overwrites existing data)
-- ============================================================================

CREATE TABLE IF NOT EXISTS email_change_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    old_email VARCHAR(160) NOT NULL,
    new_email VARCHAR(160) NOT NULL,
    code_hash VARCHAR(128) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    expires_at DATETIME NOT NULL,
    verified_at DATETIME NULL,
    cancelled_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_ecr_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_ecr_user_status (user_id, status)
) ENGINE=InnoDB;
