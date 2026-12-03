-- =====================================================================
-- PlaceMate - V1: core schema
-- Managed by Flyway. NEVER edit this file after it has been applied;
-- add a new V<n>__description.sql migration instead.
-- Enum-like columns are VARCHAR (+ CHECK) and map to Java enums with
-- @Enumerated(EnumType.STRING).
-- =====================================================================

-- ---------- users: login identity + role ----------
CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    email         VARCHAR(150) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('STUDENT', 'RECRUITER', 'ADMIN'))
);
CREATE INDEX idx_users_role ON users (role);

-- ---------- companies ----------
CREATE TABLE companies (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    name        VARCHAR(150) NOT NULL,
    industry    VARCHAR(100),
    website     VARCHAR(255),
    location    VARCHAR(150),
    description VARCHAR(2000),
    verified    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_companies PRIMARY KEY (id),
    CONSTRAINT uk_companies_name UNIQUE (name)
);

-- ---------- students (1:1 with users) ----------
CREATE TABLE students (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    user_id         BIGINT        NOT NULL,
    full_name       VARCHAR(120)  NOT NULL,
    roll_no         VARCHAR(30)   NOT NULL,
    branch          VARCHAR(80)   NOT NULL,
    cgpa            DECIMAL(4,2)  NOT NULL,
    graduation_year INT           NOT NULL,
    phone           VARCHAR(20),
    resume_path     VARCHAR(255),
    summary         VARCHAR(1000),
    created_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_students PRIMARY KEY (id),
    CONSTRAINT uk_students_user_id UNIQUE (user_id),
    CONSTRAINT uk_students_roll_no UNIQUE (roll_no),
    CONSTRAINT fk_students_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_students_cgpa CHECK (cgpa >= 0 AND cgpa <= 10)
);
CREATE INDEX idx_students_branch ON students (branch);

-- ---------- student_education ----------
CREATE TABLE student_education (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    student_id       BIGINT        NOT NULL,
    level            VARCHAR(40)   NOT NULL,
    institution      VARCHAR(150)  NOT NULL,
    board_university VARCHAR(150),
    percentage       DECIMAL(5,2),
    year_of_passing  INT,
    created_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_student_education PRIMARY KEY (id),
    CONSTRAINT fk_student_education_student FOREIGN KEY (student_id) REFERENCES students (id) ON DELETE CASCADE,
    CONSTRAINT ck_student_education_pct CHECK (percentage IS NULL OR (percentage >= 0 AND percentage <= 100))
);
CREATE INDEX idx_student_education_student ON student_education (student_id);

-- ---------- student_projects ----------
CREATE TABLE student_projects (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    student_id  BIGINT        NOT NULL,
    title       VARCHAR(150)  NOT NULL,
    description VARCHAR(2000),
    tech_stack  VARCHAR(255),
    project_url VARCHAR(255),
    created_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_student_projects PRIMARY KEY (id),
    CONSTRAINT fk_student_projects_student FOREIGN KEY (student_id) REFERENCES students (id) ON DELETE CASCADE
);
CREATE INDEX idx_student_projects_student ON student_projects (student_id);

-- ---------- recruiters (1:1 with users, N:1 with companies) ----------
-- approved = FALSE until an admin approves (Phase 2 rule: no job posting before approval)
CREATE TABLE recruiters (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       NOT NULL,
    company_id  BIGINT       NOT NULL,
    full_name   VARCHAR(120) NOT NULL,
    designation VARCHAR(100),
    phone       VARCHAR(20),
    approved    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_recruiters PRIMARY KEY (id),
    CONSTRAINT uk_recruiters_user_id UNIQUE (user_id),
    CONSTRAINT fk_recruiters_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_recruiters_company FOREIGN KEY (company_id) REFERENCES companies (id)
);
CREATE INDEX idx_recruiters_company ON recruiters (company_id);
CREATE INDEX idx_recruiters_approved ON recruiters (approved);

-- ---------- skills (master list) ----------
CREATE TABLE skills (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    name       VARCHAR(80) NOT NULL,
    category   VARCHAR(40),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_skills PRIMARY KEY (id),
    CONSTRAINT uk_skills_name UNIQUE (name)
);

-- ---------- student_skills (M:N students <-> skills) ----------
CREATE TABLE student_skills (
    student_id  BIGINT NOT NULL,
    skill_id    BIGINT NOT NULL,
    proficiency INT    NOT NULL DEFAULT 3,
    CONSTRAINT pk_student_skills PRIMARY KEY (student_id, skill_id),
    CONSTRAINT fk_student_skills_student FOREIGN KEY (student_id) REFERENCES students (id) ON DELETE CASCADE,
    CONSTRAINT fk_student_skills_skill FOREIGN KEY (skill_id) REFERENCES skills (id),
    CONSTRAINT ck_student_skills_prof CHECK (proficiency BETWEEN 1 AND 5)
);
CREATE INDEX idx_student_skills_skill ON student_skills (skill_id);

-- ---------- jobs ----------
CREATE TABLE jobs (
    id                 BIGINT        NOT NULL AUTO_INCREMENT,
    company_id         BIGINT        NOT NULL,
    posted_by_user_id  BIGINT        NOT NULL,
    title              VARCHAR(150)  NOT NULL,
    description        VARCHAR(4000) NOT NULL,
    location           VARCHAR(150),
    job_type           VARCHAR(20)   NOT NULL,
    salary_min         DECIMAL(12,2),
    salary_max         DECIMAL(12,2),
    min_cgpa           DECIMAL(4,2)  NOT NULL DEFAULT 0,
    eligible_branches  VARCHAR(255),
    deadline           DATE,
    status             VARCHAR(20)   NOT NULL DEFAULT 'OPEN',
    created_at         DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at         DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_jobs PRIMARY KEY (id),
    CONSTRAINT fk_jobs_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT fk_jobs_posted_by FOREIGN KEY (posted_by_user_id) REFERENCES users (id),
    CONSTRAINT ck_jobs_type CHECK (job_type IN ('FULL_TIME', 'PART_TIME', 'INTERNSHIP', 'CONTRACT')),
    CONSTRAINT ck_jobs_status CHECK (status IN ('OPEN', 'CLOSED')),
    CONSTRAINT ck_jobs_min_cgpa CHECK (min_cgpa >= 0 AND min_cgpa <= 10),
    CONSTRAINT ck_jobs_salary CHECK (salary_min IS NULL OR salary_max IS NULL OR salary_max >= salary_min)
);
CREATE INDEX idx_jobs_company ON jobs (company_id);
CREATE INDEX idx_jobs_posted_by ON jobs (posted_by_user_id);
CREATE INDEX idx_jobs_status_deadline ON jobs (status, deadline);
CREATE INDEX idx_jobs_title ON jobs (title);

-- ---------- job_skills (M:N jobs <-> skills) ----------
CREATE TABLE job_skills (
    job_id    BIGINT  NOT NULL,
    skill_id  BIGINT  NOT NULL,
    mandatory BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_job_skills PRIMARY KEY (job_id, skill_id),
    CONSTRAINT fk_job_skills_job FOREIGN KEY (job_id) REFERENCES jobs (id) ON DELETE CASCADE,
    CONSTRAINT fk_job_skills_skill FOREIGN KEY (skill_id) REFERENCES skills (id)
);
CREATE INDEX idx_job_skills_skill ON job_skills (skill_id);

-- ---------- applications (student applies to job) ----------
CREATE TABLE applications (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    student_id    BIGINT       NOT NULL,
    job_id        BIGINT       NOT NULL,
    status        VARCHAR(30)  NOT NULL DEFAULT 'APPLIED',
    remarks       VARCHAR(500),
    updated_by_id BIGINT,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_applications PRIMARY KEY (id),
    CONSTRAINT uk_applications_student_job UNIQUE (student_id, job_id),
    CONSTRAINT fk_applications_student FOREIGN KEY (student_id) REFERENCES students (id),
    CONSTRAINT fk_applications_job FOREIGN KEY (job_id) REFERENCES jobs (id),
    CONSTRAINT fk_applications_updated_by FOREIGN KEY (updated_by_id) REFERENCES users (id),
    CONSTRAINT ck_applications_status CHECK (status IN
        ('APPLIED', 'UNDER_REVIEW', 'SHORTLISTED', 'INTERVIEW_SCHEDULED', 'SELECTED', 'REJECTED', 'WITHDRAWN'))
);
CREATE INDEX idx_applications_job ON applications (job_id);
CREATE INDEX idx_applications_status ON applications (status);

-- ---------- interview_questions (question bank) ----------
CREATE TABLE interview_questions (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    category          VARCHAR(20)   NOT NULL,
    interview_type    VARCHAR(20)   NOT NULL,
    difficulty        VARCHAR(20)   NOT NULL,
    question_text     VARCHAR(1000) NOT NULL,
    model_answer      VARCHAR(4000),
    expected_keywords VARCHAR(1000),
    max_score         INT           NOT NULL DEFAULT 10,
    time_limit_sec    INT           NOT NULL DEFAULT 120,
    active            BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_interview_questions PRIMARY KEY (id),
    CONSTRAINT ck_iq_category CHECK (category IN ('JAVA', 'SQL', 'DBMS', 'OOP', 'HR')),
    CONSTRAINT ck_iq_type CHECK (interview_type IN ('TECHNICAL', 'HR')),
    CONSTRAINT ck_iq_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    CONSTRAINT ck_iq_max_score CHECK (max_score > 0),
    CONSTRAINT ck_iq_time_limit CHECK (time_limit_sec > 0)
);
CREATE INDEX idx_iq_cat_diff_active ON interview_questions (category, difficulty, active);

-- ---------- mock_interviews (one session) ----------
CREATE TABLE mock_interviews (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    student_id       BIGINT        NOT NULL,
    scheduled_by_id  BIGINT,
    interview_type   VARCHAR(20)   NOT NULL,
    status           VARCHAR(20)   NOT NULL DEFAULT 'SCHEDULED',
    scheduled_at     DATETIME(6),
    started_at       DATETIME(6),
    submitted_at     DATETIME(6),
    duration_min     INT           NOT NULL DEFAULT 30,
    overall_score    DECIMAL(5,2),
    overall_feedback VARCHAR(2000),
    created_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_mock_interviews PRIMARY KEY (id),
    CONSTRAINT fk_mock_interviews_student FOREIGN KEY (student_id) REFERENCES students (id),
    CONSTRAINT fk_mock_interviews_scheduled_by FOREIGN KEY (scheduled_by_id) REFERENCES users (id),
    CONSTRAINT ck_mi_type CHECK (interview_type IN ('TECHNICAL', 'HR')),
    CONSTRAINT ck_mi_status CHECK (status IN ('SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'EXPIRED')),
    CONSTRAINT ck_mi_duration CHECK (duration_min > 0),
    CONSTRAINT ck_mi_score CHECK (overall_score IS NULL OR (overall_score >= 0 AND overall_score <= 100))
);
CREATE INDEX idx_mi_student_status ON mock_interviews (student_id, status);

-- ---------- interview_answers (one row per question in a session) ----------
-- answer_text is NULL until the student answers (rows are created when the interview starts)
CREATE TABLE interview_answers (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    mock_interview_id BIGINT        NOT NULL,
    question_id       BIGINT        NOT NULL,
    answer_text       VARCHAR(4000),
    time_taken_sec    INT,
    answered_at       DATETIME(6),
    created_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_interview_answers PRIMARY KEY (id),
    CONSTRAINT uk_ia_interview_question UNIQUE (mock_interview_id, question_id),
    CONSTRAINT fk_ia_interview FOREIGN KEY (mock_interview_id) REFERENCES mock_interviews (id) ON DELETE CASCADE,
    CONSTRAINT fk_ia_question FOREIGN KEY (question_id) REFERENCES interview_questions (id),
    CONSTRAINT ck_ia_time CHECK (time_taken_sec IS NULL OR time_taken_sec >= 0)
);
CREATE INDEX idx_ia_question ON interview_answers (question_id);

-- ---------- evaluations (rubric score for one answer) ----------
-- evaluator_id NULL = scored automatically by the rule-based engine; otherwise an admin override
CREATE TABLE evaluations (
    id                 BIGINT        NOT NULL AUTO_INCREMENT,
    answer_id          BIGINT        NOT NULL,
    keyword_score      DECIMAL(5,2)  NOT NULL DEFAULT 0,
    completeness_score DECIMAL(5,2)  NOT NULL DEFAULT 0,
    clarity_score      DECIMAL(5,2)  NOT NULL DEFAULT 0,
    time_score         DECIMAL(5,2)  NOT NULL DEFAULT 0,
    total_score        DECIMAL(5,2)  NOT NULL DEFAULT 0,
    feedback           VARCHAR(2000),
    evaluator_id       BIGINT,
    overridden         BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at         DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at         DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_evaluations PRIMARY KEY (id),
    CONSTRAINT uk_evaluations_answer UNIQUE (answer_id),
    CONSTRAINT fk_evaluations_answer FOREIGN KEY (answer_id) REFERENCES interview_answers (id) ON DELETE CASCADE,
    CONSTRAINT fk_evaluations_evaluator FOREIGN KEY (evaluator_id) REFERENCES users (id),
    CONSTRAINT ck_eval_total CHECK (total_score >= 0 AND total_score <= 100)
);

-- ---------- notifications ----------
CREATE TABLE notifications (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    user_id    BIGINT       NOT NULL,
    type       VARCHAR(30)  NOT NULL,
    message    VARCHAR(500) NOT NULL,
    is_read    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_notifications PRIMARY KEY (id),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_notifications_type CHECK (type IN
        ('APPLICATION_STATUS', 'JOB_POSTED', 'INTERVIEW_SCHEDULED', 'EVALUATION_READY', 'RECRUITER_APPROVAL', 'SYSTEM'))
);
CREATE INDEX idx_notifications_user_read ON notifications (user_id, is_read);
