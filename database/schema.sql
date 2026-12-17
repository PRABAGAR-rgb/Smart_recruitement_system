-- ============================================================================
-- Smart Recruitment & Applicant Tracking System (ATS)
-- MySQL 8.x Normalized Database Schema (12 Core Tables)
-- ============================================================================

CREATE DATABASE IF NOT EXISTS smart_ats_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE smart_ats_db;

-- 1. USERS: Unified authentication & role access control
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    username VARCHAR(120),
    email VARCHAR(160) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role ENUM('CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN', 'INTERVIEWER') NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uk_users_username UNIQUE (username),
    INDEX idx_users_role_active (role, active)
) ENGINE=InnoDB;

-- 2. COMPANIES: Employer organizations
CREATE TABLE IF NOT EXISTS companies (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    industry VARCHAR(100),
    website VARCHAR(255),
    location VARCHAR(150),
    description TEXT,
    logo_url VARCHAR(255),
    contact_email VARCHAR(160),
    contact_phone VARCHAR(30),
    approval_status ENUM('PENDING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'APPROVED',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    moderation_note VARCHAR(500),
    reviewed_by_user_id BIGINT,
    reviewed_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_companies_name UNIQUE (name),
    CONSTRAINT fk_companies_reviewed_user FOREIGN KEY (reviewed_by_user_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- 2b. COMPANY_ADMINS: Company Administrator profile (1:1 with users, N:1 with companies)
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

-- 3. CANDIDATES: Candidate-specific professional profile (1:1 with users)
CREATE TABLE IF NOT EXISTS candidates (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    phone VARCHAR(30),
    location VARCHAR(150),
    headline VARCHAR(200),
    summary TEXT,
    years_of_experience INT DEFAULT 0,
    education TEXT,
    certifications TEXT,
    linkedin_url VARCHAR(255),
    portfolio_url VARCHAR(255),
    profile_picture_path VARCHAR(255),
    profile_picture_content_type VARCHAR(80),
    notify_application_updates BOOLEAN NOT NULL DEFAULT TRUE,
    notify_interview_invites BOOLEAN NOT NULL DEFAULT TRUE,
    notify_recruiter_messages BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_candidates_user UNIQUE (user_id),
    CONSTRAINT fk_candidates_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 4. RECRUITERS: Recruiter/HR profile (1:1 with users, N:1 with companies)
CREATE TABLE IF NOT EXISTS recruiters (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    job_title VARCHAR(120),
    phone VARCHAR(30),
    department VARCHAR(100),
    profile_picture_path VARCHAR(255),
    profile_picture_content_type VARCHAR(80),
    notify_application_updates BOOLEAN NOT NULL DEFAULT TRUE,
    notify_interview_invites BOOLEAN NOT NULL DEFAULT TRUE,
    notify_recruiter_messages BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_recruiters_user UNIQUE (user_id),
    CONSTRAINT fk_recruiters_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_recruiters_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

-- 4b. INTERVIEWERS: Dedicated interviewer profiles (1:1 with users)
CREATE TABLE IF NOT EXISTS interviewers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    phone VARCHAR(30),
    designation VARCHAR(120),
    department VARCHAR(100),
    specialization VARCHAR(255),
    years_of_experience INT DEFAULT 0,
    bio TEXT,
    profile_picture_path VARCHAR(255),
    profile_picture_content_type VARCHAR(80),
    notify_application_updates BOOLEAN NOT NULL DEFAULT TRUE,
    notify_interview_invites BOOLEAN NOT NULL DEFAULT TRUE,
    notify_recruiter_messages BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_interviewers_user UNIQUE (user_id),
    CONSTRAINT fk_interviewers_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 5. JOBS: Job postings created by company admins or recruiters for a company
CREATE TABLE IF NOT EXISTS jobs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recruiter_id BIGINT NULL,
    company_id BIGINT NOT NULL,
    title VARCHAR(160) NOT NULL,
    description TEXT NOT NULL,
    responsibilities TEXT,
    benefits TEXT,
    department VARCHAR(100),
    job_category VARCHAR(100),
    location VARCHAR(150) NOT NULL,
    country VARCHAR(100),
    state VARCHAR(100),
    city VARCHAR(100),
    office_location VARCHAR(255),
    employment_type ENUM('FULL_TIME', 'PART_TIME', 'INTERNSHIP', 'CONTRACT') NOT NULL DEFAULT 'FULL_TIME',
    work_mode ENUM('ONSITE', 'REMOTE', 'HYBRID') NOT NULL DEFAULT 'ONSITE',
    min_salary DECIMAL(12, 2),
    max_salary DECIMAL(12, 2),
    salary_period VARCHAR(20) NOT NULL DEFAULT 'ANNUAL',
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    salary_negotiable BOOLEAN NOT NULL DEFAULT FALSE,
    educational_qualification VARCHAR(255),
    qualifications TEXT,
    experience_level VARCHAR(60),
    min_experience INT NOT NULL DEFAULT 0,
    max_experience INT,
    vacancies INT NOT NULL DEFAULT 1,
    hiring_manager VARCHAR(150),
    assigned_recruiter_ids VARCHAR(500),
    assigned_interviewer_ids VARCHAR(500),
    interview_rounds TEXT,
    screening_criteria TEXT,
    screening_questions TEXT,
    required_documents VARCHAR(500),
    status ENUM('DRAFT', 'PENDING_APPROVAL', 'OPEN', 'PAUSED', 'FILLED', 'CLOSED', 'ARCHIVED') NOT NULL DEFAULT 'OPEN',
    opening_date DATE,
    published_at DATETIME,
    application_deadline DATE,
    reported BOOLEAN NOT NULL DEFAULT FALSE,
    report_reason VARCHAR(500),
    reported_at DATETIME,
    moderation_status ENUM('CLEAR', 'FLAGGED', 'HIDDEN_BY_ADMIN') NOT NULL DEFAULT 'CLEAR',
    moderation_note VARCHAR(500),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_jobs_recruiter FOREIGN KEY (recruiter_id) REFERENCES recruiters(id) ON DELETE RESTRICT,
    CONSTRAINT fk_jobs_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE RESTRICT,
    INDEX idx_jobs_status_location (status, location),
    INDEX idx_jobs_title (title)
) ENGINE=InnoDB;

-- 6. SKILLS: Master configurable skill catalog
CREATE TABLE IF NOT EXISTS skills (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    category VARCHAR(60) NOT NULL DEFAULT 'GENERAL',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_skills_name UNIQUE (name)
) ENGINE=InnoDB;

-- 7. JOB_SKILLS: Required/preferred skills for each job (M:N)
CREATE TABLE IF NOT EXISTS job_skills (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    required BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_job_skills_pair UNIQUE (job_id, skill_id),
    CONSTRAINT fk_job_skills_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_skills_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 8. RESUMES: PDF resumes uploaded by candidates + structured extracted metadata via PDFBox
CREATE TABLE IF NOT EXISTS resumes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    stored_file_path VARCHAR(500) NOT NULL,
    file_size BIGINT NOT NULL,
    content_type VARCHAR(100) NOT NULL DEFAULT 'application/pdf',
    extracted_text LONGTEXT,
    parse_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    parse_message VARCHAR(500),
    parsed_skills TEXT,
    detected_experience_years INT,
    parsed_education TEXT,
    parsed_certifications TEXT,
    parsed_at DATETIME,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    uploaded_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_resumes_candidate FOREIGN KEY (candidate_id) REFERENCES candidates(id) ON DELETE CASCADE,
    INDEX idx_resumes_candidate_primary (candidate_id, is_primary)
) ENGINE=InnoDB;

-- 9. CANDIDATE_SKILLS: Skills manually added or extracted from resume (M:N)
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

-- 10. APPLICATIONS: Candidate job applications with configurable pipeline stage & skill match snapshots
CREATE TABLE IF NOT EXISTS applications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    resume_id BIGINT,
    status VARCHAR(40) NOT NULL DEFAULT 'APPLIED',
    match_percentage DECIMAL(5, 2) NOT NULL DEFAULT 0.00,
    matching_skills_snapshot TEXT,
    missing_skills_snapshot TEXT,
    match_explanation TEXT,
    cover_letter TEXT,
    rejection_reason TEXT,
    applied_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_applications_job_candidate UNIQUE (job_id, candidate_id),
    CONSTRAINT fk_applications_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE,
    CONSTRAINT fk_applications_candidate FOREIGN KEY (candidate_id) REFERENCES candidates(id) ON DELETE CASCADE,
    CONSTRAINT fk_applications_resume FOREIGN KEY (resume_id) REFERENCES resumes(id) ON DELETE SET NULL,
    INDEX idx_applications_job_match (job_id, match_percentage DESC),
    INDEX idx_applications_candidate_status (candidate_id, status)
) ENGINE=InnoDB;

-- 10b. APPLICATION_STATUS_HISTORY: Timestamped pipeline stage transitions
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

-- 10c. APPLICATION_NOTES: Private internal recruiter/admin notes (never exposed to candidates)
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

-- 11. INTERVIEWS: Scheduled interview rounds for applications
CREATE TABLE IF NOT EXISTS interviews (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    scheduled_by_recruiter_id BIGINT,
    scheduled_by_user_id BIGINT NOT NULL,
    title VARCHAR(160) NOT NULL DEFAULT 'Interview Round',
    interview_type ENUM('ONLINE', 'ONSITE', 'PHONE') NOT NULL DEFAULT 'ONLINE',
    round_type VARCHAR(40) DEFAULT 'TECHNICAL',
    scheduled_at DATETIME NOT NULL,
    time_zone VARCHAR(64) NOT NULL DEFAULT 'UTC',
    duration_minutes INT NOT NULL DEFAULT 45,
    meeting_link_or_location VARCHAR(500),
    candidate_instructions TEXT,
    internal_notes TEXT,
    cancellation_reason VARCHAR(500),
    status ENUM('SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED', 'RESCHEDULED') NOT NULL DEFAULT 'SCHEDULED',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_interviews_application FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_interviews_recruiter FOREIGN KEY (scheduled_by_recruiter_id) REFERENCES recruiters(id) ON DELETE RESTRICT,
    CONSTRAINT fk_interviews_user FOREIGN KEY (scheduled_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_interviews_scheduled_at (scheduled_at)
) ENGINE=InnoDB;

-- 11b. INTERVIEW_INTERVIEWERS: Assigned staff interviewers for each interview
CREATE TABLE IF NOT EXISTS interview_interviewers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    interview_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    assigned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_interview_interviewer UNIQUE (interview_id, user_id),
    CONSTRAINT fk_ii_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_ii_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 11c. INTERVIEW_HISTORY: Audit log of schedule, reschedule, cancel, and completion events
CREATE TABLE IF NOT EXISTS interview_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    interview_id BIGINT NOT NULL,
    action VARCHAR(30) NOT NULL,
    previous_scheduled_at DATETIME,
    new_scheduled_at DATETIME,
    previous_time_zone VARCHAR(64),
    new_time_zone VARCHAR(64),
    reason VARCHAR(500),
    changed_by_user_id BIGINT NOT NULL,
    changed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ih_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_ih_user FOREIGN KEY (changed_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_ih_interview_time (interview_id, changed_at DESC)
) ENGINE=InnoDB;

-- 11d. INTERVIEW_FEEDBACK: Private structured interviewer scorecards & recommendations
CREATE TABLE IF NOT EXISTS interview_feedback (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    interview_id BIGINT NOT NULL,
    interviewer_user_id BIGINT NOT NULL,
    overall_rating INT NOT NULL,
    technical_rating INT,
    communication_rating INT,
    problem_solving_rating INT,
    job_knowledge_rating INT,
    recommendation ENUM('STRONG_HIRE', 'HIRE', 'SELECT', 'HOLD', 'REJECT', 'NO_HIRE'),
    status ENUM('DRAFT', 'SUBMITTED') NOT NULL DEFAULT 'SUBMITTED',
    strengths TEXT,
    concerns TEXT,
    summary_comments TEXT,
    submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_feedback_interview_user UNIQUE (interview_id, interviewer_user_id),
    CONSTRAINT fk_if_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_if_user FOREIGN KEY (interviewer_user_id) REFERENCES users(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

-- 12. HIRING_DECISIONS: Formal final hiring decision audit records (internal reasons kept private)
CREATE TABLE IF NOT EXISTS hiring_decisions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    decision_type ENUM('HIRE', 'REJECT', 'KEEP_IN_STAGE') NOT NULL,
    previous_stage VARCHAR(40) NOT NULL,
    resulting_stage VARCHAR(40) NOT NULL,
    internal_reason TEXT,
    decided_by_user_id BIGINT NOT NULL,
    decided_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_hd_application FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_hd_user FOREIGN KEY (decided_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_hd_app_time (application_id, decided_at DESC)
) ENGINE=InnoDB;

-- 13. OFFERS: Candidate job offers with compensation, dates, and status tracking
CREATE TABLE IF NOT EXISTS offers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    created_by_user_id BIGINT NOT NULL,
    updated_by_user_id BIGINT NOT NULL,
    job_title VARCHAR(160) NOT NULL,
    compensation_amount DECIMAL(14, 2) NOT NULL,
    compensation_currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    compensation_frequency ENUM('ANNUAL', 'MONTHLY', 'HOURLY') NOT NULL DEFAULT 'ANNUAL',
    employment_type ENUM('FULL_TIME', 'PART_TIME', 'INTERNSHIP', 'CONTRACT') NOT NULL DEFAULT 'FULL_TIME',
    work_mode ENUM('ONSITE', 'REMOTE', 'HYBRID') NOT NULL DEFAULT 'ONSITE',
    start_date DATE NOT NULL,
    expiration_date DATE NOT NULL,
    terms TEXT,
    internal_notes TEXT,
    candidate_response_note TEXT,
    status ENUM('DRAFT', 'SENT', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'WITHDRAWN') NOT NULL DEFAULT 'DRAFT',
    sent_at DATETIME,
    responded_at DATETIME,
    withdrawn_at DATETIME,
    expired_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_offers_application FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_offers_created_user FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_offers_updated_user FOREIGN KEY (updated_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_offers_app_status (application_id, status),
    INDEX idx_offers_status_exp (status, expiration_date)
) ENGINE=InnoDB;

-- 13b. OFFER_HISTORY: Timestamped audit trail of offer lifecycle changes
CREATE TABLE IF NOT EXISTS offer_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    from_status ENUM('DRAFT', 'SENT', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'WITHDRAWN'),
    to_status ENUM('DRAFT', 'SENT', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'WITHDRAWN') NOT NULL,
    note VARCHAR(500),
    changed_by_user_id BIGINT NOT NULL,
    changed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_oh_offer FOREIGN KEY (offer_id) REFERENCES offers(id) ON DELETE CASCADE,
    CONSTRAINT fk_oh_user FOREIGN KEY (changed_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_oh_offer_time (offer_id, changed_at DESC)
) ENGINE=InnoDB;

-- 14. ONBOARDING_HANDOFFS: Staff onboarding handoff created when an offer is accepted
CREATE TABLE IF NOT EXISTS onboarding_handoffs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    application_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    handoff_owner_user_id BIGINT,
    status ENUM('PENDING', 'IN_PROGRESS', 'COMPLETED') NOT NULL DEFAULT 'PENDING',
    target_start_date DATE NOT NULL,
    candidate_welcome_message TEXT,
    summary_notes TEXT,
    completed_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_onboarding_offer UNIQUE (offer_id),
    CONSTRAINT fk_onb_offer FOREIGN KEY (offer_id) REFERENCES offers(id) ON DELETE CASCADE,
    CONSTRAINT fk_onb_application FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_onb_candidate FOREIGN KEY (candidate_id) REFERENCES candidates(id) ON DELETE CASCADE,
    CONSTRAINT fk_onb_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE,
    CONSTRAINT fk_onb_owner FOREIGN KEY (handoff_owner_user_id) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_onb_status (status, target_start_date)
) ENGINE=InnoDB;

-- 14b. ONBOARDING_TASKS: Non-sensitive configurable checklist items for handoffs
CREATE TABLE IF NOT EXISTS onboarding_tasks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    handoff_id BIGINT NOT NULL,
    title VARCHAR(160) NOT NULL,
    description TEXT,
    status ENUM('PENDING', 'IN_PROGRESS', 'COMPLETED', 'SKIPPED') NOT NULL DEFAULT 'PENDING',
    owner_user_id BIGINT,
    owner_label VARCHAR(100) NOT NULL DEFAULT 'Recruiter',
    due_date DATE,
    completed_at DATETIME,
    completed_by_user_id BIGINT,
    candidate_visible BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_ot_handoff FOREIGN KEY (handoff_id) REFERENCES onboarding_handoffs(id) ON DELETE CASCADE,
    CONSTRAINT fk_ot_owner FOREIGN KEY (owner_user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_ot_completed_by FOREIGN KEY (completed_by_user_id) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_ot_handoff_due (handoff_id, due_date)
) ENGINE=InnoDB;

-- 15. NOTIFICATIONS: In-app notifications for all user roles
CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(160) NOT NULL,
    message TEXT NOT NULL,
    type ENUM(
        'APPLICATION_STATUS',
        'INTERVIEW_SCHEDULED',
        'INTERVIEW_UPDATED',
        'INTERVIEW_CANCELLED',
        'NEW_APPLICATION',
        'OFFER_SENT',
        'OFFER_ACCEPTED',
        'OFFER_DECLINED',
        'OFFER_WITHDRAWN',
        'OFFER_EXPIRED',
        'ONBOARDING_CREATED',
        'SYSTEM'
    ) NOT NULL DEFAULT 'SYSTEM',
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    related_entity_type VARCHAR(50),
    related_entity_id BIGINT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_notifications_user_read (user_id, is_read, created_at DESC)
) ENGINE=InnoDB;

-- 16. RECRUITMENT_SETTINGS: System-wide configurable recruitment workflow settings
CREATE TABLE IF NOT EXISTS recruitment_settings (
    setting_key VARCHAR(80) PRIMARY KEY,
    setting_value TEXT NOT NULL,
    updated_by_user_id BIGINT,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_rs_updated_user FOREIGN KEY (updated_by_user_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- 17. AUDIT_LOGS: Administrative audit history across jobs, applications, interviews, decisions, offers, users & settings
CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_user_id BIGINT,
    actor_email VARCHAR(160) NOT NULL,
    actor_role VARCHAR(30) NOT NULL,
    action VARCHAR(60) NOT NULL,
    entity_type VARCHAR(40) NOT NULL,
    entity_id BIGINT,
    summary VARCHAR(600) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_actor_user FOREIGN KEY (actor_user_id) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_audit_created (created_at DESC),
    INDEX idx_audit_entity (entity_type, entity_id),
    INDEX idx_audit_action (action, created_at DESC)
) ENGINE=InnoDB;

-- 18. SAVED_JOBS: Candidate-saved published job bookmarks
CREATE TABLE IF NOT EXISTS saved_jobs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_saved_job UNIQUE (candidate_id, job_id),
    CONSTRAINT fk_saved_job_candidate FOREIGN KEY (candidate_id) REFERENCES candidates(id) ON DELETE CASCADE,
    CONSTRAINT fk_saved_job_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE,
    INDEX idx_saved_jobs_candidate_created (candidate_id, created_at DESC)
) ENGINE=InnoDB;

-- 19. SUPPORT_TICKETS: Candidate help & support requests and issue reports
CREATE TABLE IF NOT EXISTS support_tickets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    subject VARCHAR(160) NOT NULL,
    message TEXT NOT NULL,
    related_job_id BIGINT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_support_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_support_job FOREIGN KEY (related_job_id) REFERENCES jobs(id) ON DELETE SET NULL,
    INDEX idx_support_user_created (user_id, created_at DESC)
) ENGINE=InnoDB;
