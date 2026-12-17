-- V12: Company Admin Job Opening Management fields, PAUSED status, and nullable recruiter_id

ALTER TABLE jobs
    MODIFY COLUMN recruiter_id BIGINT NULL,
    MODIFY COLUMN status ENUM('DRAFT', 'OPEN', 'PAUSED', 'CLOSED', 'ARCHIVED') NOT NULL DEFAULT 'OPEN',
    ADD COLUMN IF NOT EXISTS responsibilities TEXT AFTER description,
    ADD COLUMN IF NOT EXISTS job_category VARCHAR(100) AFTER department,
    ADD COLUMN IF NOT EXISTS country VARCHAR(100) AFTER location,
    ADD COLUMN IF NOT EXISTS state VARCHAR(100) AFTER country,
    ADD COLUMN IF NOT EXISTS city VARCHAR(100) AFTER state,
    ADD COLUMN IF NOT EXISTS office_location VARCHAR(255) AFTER city,
    ADD COLUMN IF NOT EXISTS salary_period VARCHAR(20) NOT NULL DEFAULT 'ANNUAL' AFTER max_salary,
    ADD COLUMN IF NOT EXISTS currency VARCHAR(10) NOT NULL DEFAULT 'USD' AFTER salary_period,
    ADD COLUMN IF NOT EXISTS salary_negotiable BOOLEAN NOT NULL DEFAULT FALSE AFTER currency,
    ADD COLUMN IF NOT EXISTS educational_qualification VARCHAR(255) AFTER salary_negotiable,
    ADD COLUMN IF NOT EXISTS experience_level VARCHAR(60) AFTER educational_qualification,
    ADD COLUMN IF NOT EXISTS max_experience INT AFTER min_experience,
    ADD COLUMN IF NOT EXISTS vacancies INT NOT NULL DEFAULT 1 AFTER max_experience,
    ADD COLUMN IF NOT EXISTS hiring_manager VARCHAR(150) AFTER vacancies,
    ADD COLUMN IF NOT EXISTS assigned_recruiter_ids VARCHAR(500) AFTER hiring_manager,
    ADD COLUMN IF NOT EXISTS assigned_interviewer_ids VARCHAR(500) AFTER assigned_recruiter_ids,
    ADD COLUMN IF NOT EXISTS interview_rounds TEXT AFTER assigned_interviewer_ids,
    ADD COLUMN IF NOT EXISTS screening_criteria TEXT AFTER interview_rounds,
    ADD COLUMN IF NOT EXISTS published_at DATETIME AFTER status;

UPDATE jobs
SET published_at = created_at
WHERE status = 'OPEN' AND published_at IS NULL;
