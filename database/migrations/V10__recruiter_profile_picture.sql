-- ============================================================================
-- Safe Migration: Recruiter profile picture metadata columns
-- Idempotent for existing MySQL deployments.
-- ============================================================================

USE smart_ats_db;

SET @r_pic_path_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'recruiters' AND COLUMN_NAME = 'profile_picture_path'
);
SET @sql_r1 := IF(
    @r_pic_path_exists = 0,
    'ALTER TABLE recruiters ADD COLUMN profile_picture_path VARCHAR(255) NULL AFTER department',
    'SELECT 1'
);
PREPARE sr1 FROM @sql_r1; EXECUTE sr1; DEALLOCATE PREPARE sr1;

SET @r_pic_type_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'recruiters' AND COLUMN_NAME = 'profile_picture_content_type'
);
SET @sql_r2 := IF(
    @r_pic_type_exists = 0,
    'ALTER TABLE recruiters ADD COLUMN profile_picture_content_type VARCHAR(80) NULL AFTER profile_picture_path',
    'SELECT 1'
);
PREPARE sr2 FROM @sql_r2; EXECUTE sr2; DEALLOCATE PREPARE sr2;
