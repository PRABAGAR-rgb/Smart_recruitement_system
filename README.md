# TalentPulse ATS — Smart Recruitment & Applicant Tracking System

A full-stack, role-based Smart Recruitment & Applicant Tracking System (ATS) built with **React 19 + Vite + Tailwind CSS v4**, **Java 25 + Spring Boot 4**, **Spring Security + JWT**, and **MySQL 8**.

---

cd "D:\projects\Smart Recruitment system\frontend"

npm run dev

cd "D:\projects\Smart Recruitment system\backend"

"C:\Users\prabh\Downloads\apache-maven-3.10.2-bin\apache-maven-3.10.2\bin\mvn.cmd" spring-boot:run

& "D:\projects\Smart Recruitment system\backend\start-backend.ps1"

& "D:\projects\Smart Recruitment system\backend\start-backend.ps1" -Restart


## Project Roadmap & Progress

- [x] **Phase 1:** Project setup, architecture, MySQL schema, Spring Boot + React skeletons, live health check
- [x] **Phase 2:** JWT Authentication, RBAC (Candidate / Recruiter / Admin), and user profiles
- [x] **Phase 3:** Job posting, multi-criteria search & filtering, PDF resume uploads, job applications, and configurable pipeline stages with private notes
- [x] **Phase 4:** Apache PDFBox resume parsing, transparent candidate-to-job matching insights, recruiter analytics dashboard, and in-app notifications
- [x] **Phase 5:** Interview scheduling (IANA time zones, online/onsite/phone, reschedule/cancel/complete history), multi-interviewer assignment, structured private interview feedback, `INTERVIEWER` role, and in-app interview notifications
- [x] **Phase 6:** Formal hiring decisions (`HIRE` / `REJECT` / `KEEP_IN_STAGE`) with private reasons, offer lifecycle management (`DRAFT` -> `SENT` -> `ACCEPTED` / `DECLINED` / `EXPIRED` / `WITHDRAWN`), audit history, offer notifications, and non-sensitive onboarding handoff & task tracking
- [x] **Phase 7:** Admin user/role management with last-admin protection, database-backed configurable recruitment settings, unified admin audit history, and role-scoped operational reporting
- [x] **Phase 8:** Environment-driven configuration, `prod` Spring profile, Docker & Docker Compose stack, liveness/readiness health checks, graceful shutdown, CI build/test workflow, and backup/deployment documentation

---

## Repository Structure

```text
Smart Recruitment system/
├── .github/workflows/ci.yml  # GitHub Actions CI (backend test/package + frontend build)
├── .env.example              # Sample root environment variables for Docker Compose
├── docker-compose.yml        # Multi-service MySQL 8 + Spring Boot + Nginx React stack
├── backend/                  # Spring Boot 4 REST API (Java 25, Maven)
│   ├── src/main/java/        # Controllers, security/JWT, entities, repositories, services, DTOs
│   ├── src/main/resources/   # application.yml, application-dev.yml, application-prod.yml
│   ├── src/test/java/        # JUnit / MockMvc unit & integration tests (H2 test profile)
│   ├── .env.example          # Sample backend environment variables
│   ├── Dockerfile            # Non-root multi-stage Java 25 production image
│   └── pom.xml               # Maven dependencies & build config
├── database/
│   ├── schema.sql                                  # MySQL 8.x schema (smart_ats_db)
│   └── migrations/
│       ├── V2__phase3_recruitment_workflow.sql     # Phase 3 safe migration
│       ├── V3__phase4_screening_insights.sql       # Phase 4 safe migration
│       ├── V4__phase5_interviews_feedback.sql      # Phase 5 safe migration
│       ├── V5__phase6_hiring_offers_onboarding.sql # Phase 6 safe migration
│       └── V6__phase7_admin_settings_audit.sql     # Phase 7 safe migration
├── frontend/                 # React 19 + Vite + Tailwind CSS v4 SPA
│   ├── public/env.js         # Runtime configuration hook for container deployments
│   ├── src/                  # API client, auth context, protected routes, pages
│   ├── .env.example          # Sample frontend environment variables
│   ├── Dockerfile            # Non-root Nginx multi-stage production image
│   ├── nginx.conf            # Reverse proxy (/api -> backend:8080) & SPA routing
│   ├── package.json          # npm scripts & dependencies
│   └── vite.config.js        # Vite configuration (port 5173)
└── README.md
```

---

## Prerequisites

Ensure the following tools are installed and available on your `PATH`:

- **Java JDK 25+** (`java -version`)
- **Apache Maven 3.9+** (`mvn -version`)
- **Node.js 20+ & npm** (`node -v`, `npm -v`)
- **MySQL Server 8.x** (`mysql --version`) running on `localhost:3306`

---

## Getting Started

### 1. Initialize the MySQL Database

Start your MySQL server and run the schema script to create the `smart_ats_db` database and its 12 core tables (`users`, `companies`, `candidates`, `recruiters`, and future-phase tables):

**PowerShell (Windows):**
```powershell
cmd /c "mysql -u root -p < database\schema.sql"
```

**Bash (macOS / Linux / Git Bash):**
```bash
mysql -u root -p < database/schema.sql
```

> **Note:** `backend/src/main/resources/application.yml` also sets `createDatabaseIfNotExist=true` in the JDBC URL, and the active `dev` profile uses `ddl-auto: update`, while running `database/schema.sql` upfront establishes the full normalized schema and constraints.
>
> **Upgrading an existing Phase 1–6 database:** Run the safe incremental migrations without losing existing rows:
> ```powershell
> cmd /c "mysql -u root -p < database\migrations\V2__phase3_recruitment_workflow.sql"
> cmd /c "mysql -u root -p < database\migrations\V3__phase4_screening_insights.sql"
> cmd /c "mysql -u root -p < database\migrations\V4__phase5_interviews_feedback.sql"
> cmd /c "mysql -u root -p < database\migrations\V5__phase6_hiring_offers_onboarding.sql"
> cmd /c "mysql -u root -p < database\migrations\V6__phase7_admin_settings_audit.sql"
> ```

---

### 2. Configure & Start the Backend (Spring Boot)

Navigate to the `backend` directory:

```powershell
cd backend
```

#### Environment Variables

Refer to `backend/.env.example` for all supported variables. Keep secrets and database credentials out of tracked source files—set them in your shell or a local untracked `.env` / `application-local.yml`:

| Variable | Default | Description |
| --- | --- | --- |
| `DB_URL` | `jdbc:mysql://localhost:3306/smart_ats_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` | MySQL JDBC connection string |
| `DB_USERNAME` | `root` | MySQL username |
| `DB_PASSWORD` | *(empty)* | MySQL password |
| `SERVER_PORT` | `8080` | Backend HTTP port |
| `SPRING_PROFILES_ACTIVE` | `dev` | Active Spring profile (`application-dev.yml` enables `show-sql: true`) |
| `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Comma-separated allowed frontend origins |
| `APP_JWT_SECRET` | *(required outside `dev`; local `dev` fallback)* | Secret key for HS256 JWT signing (**minimum 32 characters**) |
| `APP_JWT_EXPIRATION_MS` | `86400000` | JWT access token lifetime in milliseconds (default: 24 hours) |
| `APP_BOOTSTRAP_ADMIN_ENABLED` | `false` | Set `true` to seed an initial `ADMIN` account if none exists |
| `APP_BOOTSTRAP_ADMIN_NAME` | `System Administrator` | Display name for bootstrapped `ADMIN` |
| `APP_BOOTSTRAP_ADMIN_EMAIL` | *(empty)* | Email for bootstrapped `ADMIN` |
| `APP_BOOTSTRAP_ADMIN_PASSWORD` | *(empty)* | Password for bootstrapped `ADMIN` (min 8 characters) |
| `APP_UPLOAD_DIR` | `uploads/resumes` | Private directory for uploaded candidate PDF resumes |
| `APP_UPLOAD_MAX_SIZE_BYTES` | `5242880` | Maximum allowed resume size in bytes (5 MB default) |
| `APP_MAIL_ENABLED` | `false` | Set `true` to send email through the configured provider |
| `APP_MAIL_PROVIDER` | `smtp` | Delivery transport: `smtp` or `resend` (API + delivery/bounce webhooks) |
| `APP_MAIL_FROM` / `APP_MAIL_FROM_NAME` | `no-reply@talentpulse.local` / `TalentPulse ATS` | Sender address and display name |
| `APP_FRONTEND_BASE_URL` | `http://localhost:5173` | Frontend URL used in email links |
| `MAIL_HOST` / `MAIL_PORT` | `localhost` / `587` | SMTP server and port (Gmail: `smtp.gmail.com`, `587`) |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | *(empty)* | SMTP login; use a provider app password when required |
| `MAIL_SMTP_AUTH` / `MAIL_SMTP_STARTTLS_ENABLE` | `true` / `true` | SMTP authentication and STARTTLS settings |
| `APP_MAIL_PROVIDER_API_KEY` | *(empty)* | API key when `APP_MAIL_PROVIDER=resend` |
| `APP_MAIL_WEBHOOK_SECRET` | *(empty)* | Signing secret for `POST /api/v1/webhooks/email-events` delivery/bounce webhooks |
| `APP_PIPELINE_STAGES` / `app.pipeline.stages` | `APPLIED, SCREENING, INTERVIEW, OFFER, HIRED, REJECTED` | Ordered configurable application pipeline stages |

Set your credentials and JWT secret in your terminal session and launch the backend:

**PowerShell (Windows):**
```powershell
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
$env:APP_JWT_SECRET="replace-with-a-secure-random-secret-key-at-least-32-chars"
# Optional: seed an initial Admin on first startup
$env:APP_BOOTSTRAP_ADMIN_ENABLED="true"
$env:APP_BOOTSTRAP_ADMIN_EMAIL="admin@example.com"
$env:APP_BOOTSTRAP_ADMIN_PASSWORD="ReplaceWithStrongPassword123!"
# Optional: enable SMTP email delivery (prefer backend/.env for secrets)
$env:APP_MAIL_ENABLED="true"
$env:MAIL_HOST="smtp.gmail.com"
$env:MAIL_PORT="587"
$env:MAIL_USERNAME="your-address@gmail.com"
$env:MAIL_PASSWORD="your-google-app-password"
$env:APP_MAIL_FROM="your-address@gmail.com"
mvn spring-boot:run
```

**Bash (macOS / Linux / Git Bash):**
```bash
export DB_USERNAME="root"
export DB_PASSWORD="your_mysql_password"
export APP_JWT_SECRET="replace-with-a-secure-random-secret-key-at-least-32-chars"
# Optional: seed an initial Admin on first startup
export APP_BOOTSTRAP_ADMIN_ENABLED="true"
export APP_BOOTSTRAP_ADMIN_EMAIL="admin@example.com"
export APP_BOOTSTRAP_ADMIN_PASSWORD="ReplaceWithStrongPassword123!"
# Optional: enable SMTP email delivery (prefer backend/.env for secrets)
export APP_MAIL_ENABLED="true"
export MAIL_HOST="smtp.gmail.com"
export MAIL_PORT="587"
export MAIL_USERNAME="your-address@gmail.com"
export MAIL_PASSWORD="your-google-app-password"
export APP_MAIL_FROM="your-address@gmail.com"
mvn spring-boot:run
```

The API starts on **`http://localhost:8080`**.

For Gmail, use your full Gmail address as `MAIL_USERNAME` and `APP_MAIL_FROM`, and a Google **App Password** as `MAIL_PASSWORD` (requires 2-Step Verification). Do not use your normal Google account password or commit real credentials. For Docker Compose, put the same values in the root `.env` copied from `.env.example`; Compose passes them into the backend container. Leave `APP_MAIL_ENABLED=false` until SMTP credentials are configured. The `prod` profile inherits the SMTP settings from `application.yml`.

---

### 3. Configure & Start the Frontend (React + Vite)

Open a **new terminal** and navigate to the `frontend` directory:

```powershell
cd frontend
```

#### Environment Variables (Optional)

By default, the Axios client (`frontend/src/api/axiosClient.js`) connects to `http://localhost:8080/api/v1`. If your backend runs on a different URL or port, copy `frontend/.env.example` to `frontend/.env` and update `VITE_API_BASE_URL`:

**PowerShell:**
```powershell
Copy-Item .env.example .env
```

**Bash:**
```bash
cp .env.example .env
```

#### Install Dependencies & Run Dev Server

```powershell
npm install
npm run dev
```

> **Windows PowerShell Note:** If `npm` is blocked by execution policy (`npm.ps1 cannot be loaded`), run `npm.cmd install` and `npm.cmd run dev`.

The frontend starts on **`http://localhost:5173`**.

---

## Phase 2 Authentication & RBAC API Overview

| Method & Path | Access | Description |
| --- | --- | --- |
| `GET /api/v1/health` | Public | Verifies API and MySQL connectivity |
| `GET /api/v1/health/live`, `/ready` | Public | Process liveness and DB + private upload storage readiness checks |
| `POST /api/v1/auth/register` | Public | Registers a `CANDIDATE` account (privileged roles are rejected) and returns a JWT |
| `POST /api/v1/auth/login` | Public | Authenticates email/password with BCrypt and returns a JWT |
| `GET /api/v1/auth/me` | Authenticated | Returns the current user's summary |
| `GET / PUT /api/v1/candidate/profile` | `CANDIDATE` | Read and update Candidate profile |
| `GET / PUT /api/v1/recruiter/profile` | `RECRUITER` | Read and update Recruiter profile and company info |
| `GET / POST /api/v1/admin/users` | `ADMIN` | List users and provision `RECRUITER`, `INTERVIEWER`, `ADMIN`, or `CANDIDATE` accounts |
| `PATCH /api/v1/admin/users/{id}/status` | `ADMIN` | Activate or deactivate a user account |
| `GET /api/v1/admin/companies` | `ADMIN` | List employer companies |
| `GET /api/v1/admin/recruiters` | `ADMIN` | List recruiter profiles for job ownership assignment |
| `GET /api/v1/jobs`, `GET /api/v1/jobs/{id}` | Public | Browse/search published (`OPEN`) jobs and view job details |
| `GET / POST / PUT /api/v1/manage/jobs` | `RECRUITER`, `ADMIN` | List, create, and edit owned jobs (Admins see all jobs) |
| `POST /api/v1/manage/jobs/{id}/{publish\|close\|archive}` | `RECRUITER`, `ADMIN` | Transition job lifecycle state (`OPEN`, `CLOSED`, `ARCHIVED`) |
| `GET / POST / PATCH / DELETE /api/v1/candidate/resumes` | `CANDIDATE` | Upload private PDF resumes (auto-parsed via PDFBox), replace, re-parse, set primary, or delete |
| `POST /api/v1/candidate/resumes/{id}/replace` & `/parse` | `CANDIDATE` | Replace an existing resume PDF or re-run structured PDFBox extraction |
| `GET /api/v1/resumes/{id}/download` | Owner / Managing Recruiter / Assigned Interviewer / `ADMIN` | Secure PDF resume download |
| `POST / GET /api/v1/candidate/applications` | `CANDIDATE` | Submit application (duplicates blocked, match insight computed) and view personal status history |
| `GET /api/v1/pipeline/stages` | Authenticated | Retrieve configured application pipeline stages |
| `GET /api/v1/manage/jobs/{jobId}/applications` | `RECRUITER`, `ADMIN` | Review applicants with match score filtering (`minMatch`) & sorting (`sortBy`) |
| `POST /api/v1/manage/applications/{id}/recalculate-match` | `RECRUITER`, `ADMIN` | Refresh candidate-to-job match score & explanation |
| `PATCH /api/v1/manage/applications/{id}/stage` | `RECRUITER`, `ADMIN` | Move application stage, record timestamped history, and notify candidate |
| `POST /api/v1/manage/applications/{id}/notes` | `RECRUITER`, `ADMIN` | Add private internal recruiter/admin notes (hidden from candidates) |
| `GET /api/v1/manage/analytics` | `RECRUITER`, `ADMIN` | Role-scoped recruitment KPIs, stage funnel, trends, time-to-hire, and recent activity |
| `GET /api/v1/manage/interviewers` | `RECRUITER`, `ADMIN` | List active interviewers, admins, and same-company recruiters for interview panels |
| `GET / POST /api/v1/manage/interviews`, `/applications/{appId}` | `RECRUITER`, `ADMIN` | Schedule interviews (auto-advances `APPLIED`/`SCREENING` -> `INTERVIEW`) and list managed rounds |
| `PUT /api/v1/manage/interviews/{id}/reschedule`, `POST /cancel`, `POST /complete` | `RECRUITER`, `ADMIN` | Reschedule, cancel, or complete interviews with audit history and in-app notifications |
| `GET /api/v1/candidate/interviews` | `CANDIDATE` | View personal upcoming & past interviews (excludes private internal notes & feedback) |
| `GET /api/v1/interviews/assigned` | `INTERVIEWER`, `RECRUITER`, `ADMIN` | View assigned interview panels and submitted scorecards |
| `PUT /api/v1/interviews/{id}/feedback` | Assigned `INTERVIEWER`, `RECRUITER`, `ADMIN` | Submit or update structured private interview feedback (`rating`, `recommendation`, comments) |
| `GET / POST /api/v1/manage/applications/{appId}/decisions` & `/decision` | `RECRUITER`, `ADMIN` | Record & audit formal hiring decisions (`HIRE`, `REJECT`, `KEEP_IN_STAGE`) with private internal reasons |
| `GET / POST / PUT /api/v1/manage/offers` | `RECRUITER`, `ADMIN` | List, draft, and edit candidate offers; list application offers via `/manage/applications/{appId}/offers` |
| `POST /api/v1/manage/offers/{id}/{send\|withdraw\|expire}` | `RECRUITER`, `ADMIN` | Transition offer status with audit history (`offer_history`) and in-app notifications |
| `GET / POST /api/v1/candidate/offers`, `/{id}/{accept\|decline}` | `CANDIDATE` | View personal sent/finalized offers (drafts & internal notes hidden) and accept or decline |
| `GET / PUT / POST / PATCH /api/v1/manage/onboarding` | `RECRUITER`, `ADMIN` | Manage onboarding handoffs created on offer acceptance and assign/track non-sensitive checklist tasks |
| `GET / PATCH /api/v1/candidate/onboarding` | `CANDIDATE` | View candidate-visible onboarding milestones and complete candidate-assigned orientation tasks |
| `GET / PATCH /api/v1/notifications`, `/read`, `/read-all` | Authenticated | View in-app notifications and mark individual or all notifications as read |
| `GET / PATCH /api/v1/admin/users/search`, `/{id}` | `SUPER_ADMIN`, `ADMIN` | Search, filter, paginate, and inspect user account details |
| `PATCH /api/v1/admin/users/{id}/role` | `SUPER_ADMIN`, `ADMIN` | Update user RBAC roles (`CANDIDATE`, `INTERVIEWER`, `RECRUITER`, `COMPANY_ADMIN`, `SUPER_ADMIN`) with last-admin protection |
| `GET / PUT /api/v1/admin/settings` | `SUPER_ADMIN`, `ADMIN` | Configure pipeline stages, enabled interview types, and onboarding task templates safely |
| `GET /api/v1/admin/audit-logs` | `SUPER_ADMIN`, `ADMIN` | Query filtered & paginated system audit history (passwords, tokens & resumes excluded) |
| `GET /api/v1/manage/reports/operational` | `RECRUITER`, `COMPANY_ADMIN`, `SUPER_ADMIN`, `ADMIN` | Role-scoped operational reports: assigned-job (Recruiter), company-wide (Company Admin), or platform-wide (Super Admin) |
| `GET /api/v1/pipeline/interview-types` | Authenticated | Retrieve currently enabled interview formats (`ONLINE`, `ONSITE`, `PHONE`) |
| `POST /api/v1/company-registrations` | Public | Submit a `PENDING` employer registration proposal for Super Admin approval (no privileged user created) |
| `POST /api/v1/jobs/{id}/report` | Authenticated | Flag a published job listing for Super Admin moderation review |
| `GET /api/v1/super-admin/role-hierarchy` | `SUPER_ADMIN` only | Retrieve the four-tier Role Hierarchy definition exclusively for Super Admin (`403` for all other roles) |
| `GET / POST / PATCH /api/v1/super-admin/*` | `SUPER_ADMIN`, `ADMIN` | Platform KPIs, company approval/rejection, company suspend/reactivate, and job moderation (`CLEAR`, `FLAGGED`, `HIDDEN_BY_ADMIN`) |
| `GET / PUT / POST / PATCH /api/v1/company-admin/*` | `COMPANY_ADMIN` | Single-company overview (server-derived tenant), update own company profile, invite company recruiters, assign recruiters to jobs |

---

## Four-Tier Role Hierarchy (`/admin/role-hierarchy` — Super Admin Only)

The platform implements strict role isolation across four primary workspaces plus legacy `ADMIN` and `INTERVIEWER`:

1. **Super Admin (`SUPER_ADMIN`) — `/admin/dashboard` & `/admin/role-hierarchy`**
   - Complete platform control: platform-wide metrics, Role Hierarchy overview (`/admin/role-hierarchy`), company registration approvals/rejections, company suspension/reactivation, job moderation, user & role provisioning, configurable platform settings, and audit logs.
   - Blocked from candidate-only and tenant-scoped `COMPANY_ADMIN` personal routes (`403 Forbidden`).
2. **Company Admin (`COMPANY_ADMIN`) — `/company/dashboard`**
   - Single-company administration derived strictly server-side from `company_admins`: manage own company profile, add company recruiters, create/publish company vacancies, assign/reassign recruiters within own company, and review company applicants/metrics.
   - Cannot access `/admin/role-hierarchy`, Super Admin controls, or any other company's data (`403 Forbidden`).
3. **Recruiter / HR (`RECRUITER`) — `/recruiter/dashboard`**
   - Strictly scoped to assigned vacancies: review applicants and private resumes for assigned jobs, transition pipeline stages, record shortlists/rejections and private notes, schedule interviews, and manage offers/onboarding.
   - Blocked from `/admin/role-hierarchy`, unassigned jobs, company administration, and platform administration (`403 Forbidden`).
4. **Candidate (`CANDIDATE`) — `/candidate/dashboard`**
   - Public job discovery across active, approved companies; personal profile & private PDF resume management; duplicate-protected applications; personal application tracking, interviews, offers, and onboarding tasks.
   - Blocked from `/admin/role-hierarchy` and all staff/admin endpoints (`403 Forbidden`).

---

## Initial Super Admin Bootstrap & Username/Email Login

- Login (`POST /api/v1/auth/login`) accepts either a user's unique **username** or **email** (`identifier`, `username`, or `email` alongside `password`), preserving full compatibility for existing email-only accounts.
- To bootstrap the initial `SUPER_ADMIN` account securely in local development without committing credentials:
  1. Set these environment variables in your shell or gitignored local `backend/.env` before starting the backend in `dev` profile (`V8__phase9_user_username_and_bootstrap.sql` applied on MySQL):
     ```env
     SMART_ATS_ADMIN_USERNAME=<your-initial-super-admin-username>
     SMART_ATS_ADMIN_PASSWORD=<strong-initial-password-min-8-chars>
     SMART_ATS_ADMIN_ROLE=SUPER_ADMIN
     ```
  2. Start the backend (`mvn spring-boot:run`). `AdminBootstrapRunner` seeds the single `SUPER_ADMIN` user once with a **BCrypt** password hash and `active = true`, never logs passwords, and skips on subsequent restarts once a `SUPER_ADMIN` exists.

---

## Running Tests & Production Builds

### Backend Tests
Backend integration tests run against an isolated in-memory H2 database (`test` profile) and do not require a running MySQL instance:
```powershell
cd backend
mvn test
```

### Frontend Production Build & Preview
```powershell
cd frontend
npm run build
npm run preview
```

---

## Containerized Deployment (Docker & Docker Compose)

The repository includes non-root multi-stage container builds for both services (`backend/Dockerfile`, `frontend/Dockerfile`) and a full-stack `docker-compose.yml` (`mysql:8.4` + Spring Boot backend + unprivileged Nginx frontend).

1. **Create your local `.env` from the root template (excluded from git):**
   ```powershell
   Copy-Item .env.example .env
   ```
   Update `MYSQL_USER`, `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD`, `APP_JWT_SECRET` (32+ random chars), `APP_CORS_ALLOWED_ORIGINS`, and (for initial setup only) `APP_BOOTSTRAP_ADMIN_*`. To enable email, set `APP_MAIL_ENABLED=true`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, and `APP_MAIL_FROM` in this same `.env` file.

2. **Build and launch the stack:**
   ```bash
   docker compose up -d --build
   docker compose ps
   ```
   - Frontend (Nginx): `http://localhost` (or `http://localhost:${FRONTEND_PORT}`)
   - Backend API: `http://localhost:8080/api/v1/health/ready`
   - Nginx proxies `/api/` to `backend:8080`, and `frontend/public/env.js` can be overridden at runtime via `API_BASE_URL` without rebuilding the frontend image.

3. **Graceful shutdown & restarts:**
   - The backend uses `server.shutdown=graceful` with a 30s drain window (`stop_grace_period: 35s` in Compose). Use `docker compose stop` or `docker compose down` (without `-v` to preserve MySQL and upload volumes).

---

## Manual Release Build & Production Deployment Checklist

1. **Build & verify artifacts locally or via CI (`.github/workflows/ci.yml`):**
   ```bash
   cd backend && mvn -B test && mvn -B -DskipTests package
   cd ../frontend && VITE_API_BASE_URL=/api/v1 npm ci && npm run build
   ```
   - Backend executable JAR: `backend/target/smart-recruitment-backend-0.0.1-SNAPSHOT.jar`
   - Frontend static bundle: `frontend/dist/`
2. **Database initialization/migration:**
   - Fresh install: `mysql -u <user> -p < database/schema.sql`
   - Existing install: apply `V2` through `V8` in `database/migrations/` sequentially before booting `SPRING_PROFILES_ACTIVE=prod` (since `prod` enforces `ddl-auto=validate`).
3. **Production checklist before going live:**
   - Set `SPRING_PROFILES_ACTIVE=prod` (disables SQL logging, whitelabel error pages, and stack traces).
   - Provide unique, strong `APP_JWT_SECRET` (>= 32 bytes) and dedicated non-root `DB_USERNAME` / `DB_PASSWORD`.
   - Restrict `APP_CORS_ALLOWED_ORIGINS` to your exact HTTPS frontend origin(s) — never `*`.
   - Terminate TLS (HTTPS) at your load balancer or outer reverse proxy.
   - Disable `APP_BOOTSTRAP_ADMIN_ENABLED=false` after creating the initial `ADMIN` account.
   - Ensure `APP_UPLOAD_DIR` points to persistent storage outside web roots and verify `/api/v1/health/ready` returns `200 UP`.

---

## Backup & Restore Guide

### MySQL Database
- **Backup (Docker Compose):**
  ```bash
  docker compose exec -T db mysqldump -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" --single-transaction --routines --triggers "$MYSQL_DATABASE" > backups/smart_ats_backup_$(date +%F).sql
  ```
- **Restore (Docker Compose):**
  ```bash
  docker compose exec -T db mysql -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" "$MYSQL_DATABASE" < backups/smart_ats_backup_YYYY-MM-DD.sql
  ```
- **Local MySQL:** Use `mysqldump -u root -p --single-transaction smart_ats_db > backup.sql` and `mysql -u root -p smart_ats_db < backup.sql`.

### Uploaded Private Resumes (`uploads/`)
- **Backup (Docker volume `uploads_data`):**
  ```bash
  docker run --rm -v smart-recruitment-system_uploads_data:/data:ro -v "$PWD/backups:/backup" alpine tar czf /backup/uploads_backup_$(date +%F).tar.gz -C /data .
  ```
- **Restore (Docker volume `uploads_data`):**
  ```bash
  docker run --rm -v smart-recruitment-system_uploads_data:/data -v "$PWD/backups:/backup" alpine tar xzf /backup/uploads_backup_YYYY-MM-DD.tar.gz -C /data
  ```
- **Local filesystem:** Back up and restore the directory configured by `APP_UPLOAD_DIR` (`backend/uploads/resumes` by default).

---

## Troubleshooting

- **Backend fails at startup with `"JWT secret is not configured"`:**
  - Set `APP_JWT_SECRET` in your shell environment to a string of at least 32 characters before running `mvn spring-boot:run` or `SPRING_PROFILES_ACTIVE=prod`.
- **Backend fails to connect to MySQL (`Access denied` / `Communications link failure`):**
  - Confirm MySQL Server 8.x is running on port `3306` and verify `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`.
  - Note that if an untracked local `backend/application.yml` exists in `backend/`, Spring Boot loads it with higher priority than `src/main/resources/application.yml`.
- **Backend `prod` profile fails with Hibernate schema validation errors:**
  - Apply `database/schema.sql` or missing incremental scripts from `database/migrations/` before starting with `SPRING_PROFILES_ACTIVE=prod` (`ddl-auto: validate`).
- **Frontend shows `"Backend API unreachable"` or CORS errors:**
  - Confirm the backend is running, check `/api/v1/health/ready`, and verify `APP_CORS_ALLOWED_ORIGINS` matches your browser origin (or use `/api/v1` via Nginx reverse proxy).

---

## Transactional Email & Inbox Placement Setup (Domain, SPF, DKIM, DMARC)

Sending transactional emails (login alerts, recruiter application updates, and account-deletion confirmation codes) from a personal Gmail address (`@gmail.com`) limits deliverability and lacks delivery/bounce tracking. For production inbox placement, send from a **verified company domain** using the built-in **Resend** transactional provider (`APP_MAIL_PROVIDER=resend`).

> **Important:** Never spoof `@gmail.com` or other free webmail domains in `APP_MAIL_FROM`, and never promise Primary-tab placement (inbox placement is controlled by each recipient provider).

### 1. Backend Environment Settings (`backend/.env`, never committed)

```dotenv
APP_MAIL_ENABLED=true
APP_MAIL_PROVIDER=resend
APP_MAIL_FROM=careers@yourdomain.com
APP_MAIL_FROM_NAME=TalentPulse ATS
APP_MAIL_REPLY_TO=careers@yourdomain.com
APP_FRONTEND_BASE_URL=https://yourdomain.com
APP_MAIL_PROVIDER_API_URL=https://api.resend.com/emails
APP_MAIL_PROVIDER_API_KEY=<your-resend-api-key>
APP_MAIL_WEBHOOK_SECRET=<your-resend-whsec-signing-secret>
APP_MAIL_WEBHOOK_TOLERANCE_SECONDS=300
```

- All messages use HTTPS (or `STARTTLS` required via `MAIL_SMTP_STARTTLS_REQUIRED=true` when `smtp` is used), a consistent recognizable `From` name and address, a valid `Reply-To`, and both `text` + `html` (`multipart/alternative`) bodies.
- `EmailService` rejects personal/local domains (`@gmail.com`, `*.local`) when `APP_MAIL_PROVIDER=resend` so the visible `From` domain always aligns with your authenticated sending domain.

### 2. Required DNS Records (Domain Owner Setup)

In your Resend dashboard, add your sending domain (e.g. `mail.yourdomain.com` or `yourdomain.com`) and publish the exact records Resend provides in your DNS provider:

1. **SPF (`TXT` / `MX` on your Return-Path / bounce subdomain, e.g. `send.yourdomain.com`):**
   - Authorizes Resend's mail servers to send on behalf of your domain (`v=spf1 include:amazonses.com ~all` or the exact Resend-provided value).
2. **DKIM (`TXT` or `CNAME`, e.g. `resend._domainkey.yourdomain.com`):**
   - Publishes your domain's public key so receiving servers verify message integrity and `d=yourdomain.com` alignment.
3. **DMARC (`TXT` on `_dmarc.yourdomain.com`):**
   - Start with monitoring (`v=DMARC1; p=none; rua=mailto:dmarc@yourdomain.com; adkim=r; aspf=r`), verify `dmarc=pass`, then tighten to `p=quarantine` or `p=reject`.
   - Ensure the visible `APP_MAIL_FROM` domain (`@yourdomain.com`) matches the DKIM/SPF-authenticated domain.

### 3. Delivery, Bounce & Authentication Verification

1. **Test mailboxes:** Trigger a candidate login alert, a recruiter status update (`Notify Candidate`), and an account-deletion confirmation code to both a **Gmail** mailbox and a second provider (e.g. **Outlook.com** / **Proton Mail**).
2. **Check email authentication headers:**
   - In Gmail, open the received message → **⋮ (More)** → **Show original**.
   - Confirm `SPF: PASS` (aligned domain), `DKIM: PASS` (`d=yourdomain.com`), and `DMARC: PASS`.
3. **Check provider delivery events:**
   - Configure a Resend webhook pointing to `POST https://<your-api-host>/api/v1/webhooks/email-events` subscribed to `email.sent`, `email.delivered`, `email.delivery_delayed`, `email.bounced`, and `email.failed`, and set `APP_MAIL_WEBHOOK_SECRET`.
   - Inspect real-time delivery states (`Accepted by mail provider`, `Delivered`, `Deferred`, `Bounced`, `Failed`) in the Recruiter Applications inbox, the Candidate Profile deletion section, the `email_delivery_events` table, and backend logs (which never record passwords, confirmation codes, or tokens).
