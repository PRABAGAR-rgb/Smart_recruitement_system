-- ============================================================================
-- Safe Migration: Optional unique username column for username/email login
-- Idempotent for existing MySQL deployments.
-- ============================================================================

USE smart_ats_db;

SET @u_username_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND COLUMN_NAME = 'username'
);
SET @sql_u1 := IF(
    @u_username_exists = 0,
    'ALTER TABLE users ADD COLUMN username VARCHAR(120) NULL AFTER full_name',
    'SELECT 1'
);
PREPARE su1 FROM @sql_u1; EXECUTE su1; DEALLOCATE PREPARE su1;

SET @u_uk_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND INDEX_NAME = 'uk_users_username'
);
SET @sql_u2 := IF(
    @u_uk_exists = 0,
    'ALTER TABLE users ADD CONSTRAINT uk_users_username UNIQUE (username)',
    'SELECT 1'
);
PREPARE su2 FROM @sql_u2; EXECUTE su2; DEALLOCATE PREPARE su2;
