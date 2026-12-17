-- ============================================================================
-- Safe Migration: Candidate profile picture metadata columns
-- Idempotent for existing MySQL deployments.
-- ============================================================================

USE smart_ats_db;

SET @c_pic_path_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'candidates' AND COLUMN_NAME = 'profile_picture_path'
);
SET @sql_c1 := IF(
    @c_pic_path_exists = 0,
    'ALTER TABLE candidates ADD COLUMN profile_picture_path VARCHAR(255) NULL AFTER portfolio_url',
    'SELECT 1'
);
PREPARE sc1 FROM @sql_c1; EXECUTE sc1; DEALLOCATE PREPARE sc1;

SET @c_pic_type_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'candidates' AND COLUMN_NAME = 'profile_picture_content_type'
);
SET @sql_c2 := IF(
    @c_pic_type_exists = 0,
    'ALTER TABLE candidates ADD COLUMN profile_picture_content_type VARCHAR(80) NULL AFTER profile_picture_path',
    'SELECT 1'
);
PREPARE sc2 FROM @sql_c2; EXECUTE sc2; DEALLOCATE PREPARE sc2;
