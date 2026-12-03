<div align="center">

# PlaceMate

### Smart Placement and Mock Interview Evaluation Portal

A full-stack campus-placement platform where **students** discover jobs, apply and practise timed mock interviews with transparent feedback, **recruiters** post jobs and review applicants, and **administrators** keep the whole process under control.

[![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Spring Security](https://img.shields.io/badge/Spring%20Security-JWT-6DB33F?logo=springsecurity&logoColor=white)](https://spring.io/projects/spring-security)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?logo=mysql&logoColor=white)](https://www.mysql.com/)
[![Flyway](https://img.shields.io/badge/Flyway-migrations-CC0200?logo=flyway&logoColor=white)](https://flywaydb.org/)
[![Maven](https://img.shields.io/badge/Maven-wrapper-C71A36?logo=apachemaven&logoColor=white)](https://maven.apache.org/)
[![Frontend](https://img.shields.io/badge/Frontend-HTML%20%7C%20CSS%20%7C%20Vanilla%20JS-blue)](#5-technology-stack)
[![Tests](https://img.shields.io/badge/tests-278%20passing-brightgreen)](#15-testing)
[![Evaluation](https://img.shields.io/badge/mock%20interview%20scoring-rule--based-informational)](#7-application-workflow)

</div>

---

## Table of Contents

1. [Project Overview](#1-project-overview)
2. [Project Vision and Problem Statement](#2-project-vision-and-problem-statement)
3. [Key Features](#3-key-features)
4. [User Roles and Permissions](#4-user-roles-and-permissions)
5. [Technology Stack](#5-technology-stack)
6. [System Architecture](#6-system-architecture)
7. [Application Workflow](#7-application-workflow)
8. [Database Design](#8-database-design)
9. [Project Structure](#9-project-structure)
10. [API Documentation](#10-api-documentation)
11. [Installation and Prerequisites](#11-installation-and-prerequisites)
12. [MySQL Database Configuration](#12-mysql-database-configuration)
13. [Environment Variables](#13-environment-variables)
14. [Running the Application on Windows](#14-running-the-application-on-windows)
15. [Testing](#15-testing)
16. [Security Features](#16-security-features)
17. [Screenshots](#17-screenshots)
18. [Current Limitations](#18-current-limitations)
19. [Future Enhancements](#19-future-enhancements)
20. [Contributing](#20-contributing)
21. [License](#21-license)

---

## 1. Project Overview

**PlaceMate** is a Java full-stack web application that digitises the campus placement process. It exposes a RESTful **Spring Boot 3** backend (Spring MVC, Spring Data JPA/Hibernate, Spring Security with stateless **JWT** authentication) backed by **MySQL**, and ships a lightweight **HTML/CSS/vanilla-JavaScript** frontend that is served by the same application.

Three roles share one platform, each with its own dashboard and server-enforced permissions:

| Role | What they do in PlaceMate |
|---|---|
| **Student** | Register, browse open jobs, apply, track application status, take timed mock interviews and review scored feedback |
| **Recruiter** | Register with company details, get approved by an admin, post and edit jobs, review applicants and update their status |
| **Administrator** | Approve or reject recruiters, create jobs for any company, oversee all applications and change their status |

> **How mock interviews are scored:** the evaluation is **rule-based and keyword-based**. It is a transparent, deterministic scoring rubric. It does **not** use AI or any external AI service.

---

## 2. Project Vision and Problem Statement

**The problem.** Campus placements are often coordinated with spreadsheets, chat groups and e-mail. That leads to scattered student data, no reliable record of who applied where, recruiters sifting through candidates who do not meet the criteria, and students who get no structured interview practice or feedback.

**The vision.** PlaceMate puts the whole flow in one secure system:

- one place to publish openings and apply for them, with **eligibility rules enforced automatically** (minimum CGPA, eligible branches, deadline, open/closed);
- a **tracked application lifecycle** that students and recruiters both see;
- **gatekeeping of recruiters** so that only admin-approved recruiters can publish jobs;
- **timed mock interviews** with an explainable score, written feedback and model answers, so students know exactly what to improve.

---

## 3. Key Features

Everything below is implemented and covered by tests.

| Area | Feature |
|---|---|
| **Authentication** | Student and recruiter self-registration; login that returns a JWT (60-minute lifetime by default); `GET /api/auth/me`; change password. There is **no** public admin registration. |
| **Recruiter approval** | New recruiters start *not approved*. An admin approves or rejects them from the admin dashboard. Only approved recruiters can post jobs or see applicants. |
| **Jobs** | Recruiters and admins create and update jobs (title, description, location, type, salary range, minimum CGPA, eligible branches, deadline, open/closed). Students browse open jobs with title search and pagination. |
| **Applications** | One application per student per job (duplicates return 409). Eligibility is checked on apply. Students track their statuses. Recruiters and admins update statuses with remarks. |
| **Mock interviews** | Random questions from a seeded question bank (Java, SQL, DBMS, OOP, HR); a server-side timer; answer submission; rule-based scoring; per-question and overall feedback; model answers revealed after submission; saved history. |
| **Role dashboards** | Separate Student, Recruiter and Admin screens with login and registration forms. |
| **Security** | BCrypt hashing, role checks against the database on every request, strict password policy, CORS allow-list, uniform JSON errors. See [Security Features](#16-security-features). |
| **Data layer** | 16 tables managed by Flyway migrations, with seed data for a quick start. |
| **Quality** | 278 automated tests (unit, MockMvc integration and database tests). |

---

## 4. User Roles and Permissions

Permissions are enforced on the server (URL rules **and** method-level `@PreAuthorize`). The role is read from the database on every request, never trusted from the token.

| Capability | Student | Recruiter (approved) | Recruiter (not approved) | Admin |
|---|:---:|:---:|:---:|:---:|
| Register / log in / view own profile / change password | yes | yes | yes | login only |
| Browse open jobs (`/api/jobs`) | yes | yes | yes | yes |
| Apply for a job and view own applications | yes | no | no | no |
| Take mock interviews and view own results | yes | no | no | no |
| Create and edit **own** jobs | no | yes | no | any job |
| View applicants of own jobs and update statuses | no | yes | no | all applications |
| Create a job for any company | no | no | no | yes |
| Approve or reject recruiters | no | no | no | yes |

### Student
Registers with name, email, password, phone, roll number, branch, CGPA and graduation year. Can only apply to jobs that are open, before the deadline, and for which their CGPA and branch qualify. Mock interviews and results are private to the student.

### Recruiter
Registers with personal and company details (the company is linked by name if it already exists, otherwise a new *unverified* company is created). Can log in immediately but sees a *waiting for approval* banner and cannot publish jobs until an admin approves. A recruiter can only see and edit jobs they posted.

### Administrator
The admin account is activated from the `ADMIN_PASSWORD` environment variable on first start (see [Environment Variables](#13-environment-variables)). Admins approve or reject recruiters, create jobs for any company, and can review and update all applications.

---

## 5. Technology Stack

| Layer | Technology |
|---|---|
| **Language / runtime** | Java 21 |
| **Framework** | Spring Boot 3.5 (Spring MVC, Spring Data JPA, Spring Security, Bean Validation) |
| **Persistence** | Hibernate (JPA), MySQL 8, HikariCP connection pool |
| **Schema management** | Flyway versioned migrations (`ddl-auto=validate`) |
| **Authentication** | Stateless JWT (JJWT 0.12.7, HS256), BCrypt password hashing |
| **Frontend** | HTML5, CSS3, vanilla JavaScript (no framework), served from `src/main/resources/static` |
| **Build** | Maven (Maven Wrapper included, so Maven does not need to be installed) |
| **Testing** | JUnit 5, Mockito, AssertJ, Spring MockMvc, Spring Security Test, H2 (isolated tests only) |
| **Other** | Lombok, SLF4J/Logback logging |

---

## 6. System Architecture

PlaceMate is a **layered monolith**: a single Spring Boot application serves both the REST API and the static frontend.

```mermaid
flowchart TB
    subgraph Browser["Browser"]
        UI["Static frontend<br/>HTML + CSS + vanilla JS<br/>(index, student, recruiter, admin)"]
        SS[("sessionStorage<br/>JWT")]
        UI --- SS
    end

    subgraph App["Spring Boot application (single deployable)"]
        direction TB
        subgraph Sec["Spring Security filter chain (stateless)"]
            CORS["CORS<br/>allow-listed origins"]
            JWTF["JwtAuthFilter<br/>verify JWT, then load user + role from DB"]
            RULES["URL rules and @PreAuthorize<br/>@RequiresApprovedRecruiter"]
            CORS --> JWTF --> RULES
        end

        subgraph Web["Controllers (HTTP only)"]
            C1["AuthController"]
            C2["JobController"]
            C3["RecruiterJobController"]
            C4["AdminJobController<br/>AdminRecruiterController"]
            C5["StudentApplicationController<br/>StudentInterviewController"]
            C6["HealthController"]
        end

        subgraph Svc["Services (business logic, transactions)"]
            S1["AuthService"]
            S2["JobService"]
            S3["ApplicationService"]
            S4["InterviewService"]
            S5["RecruiterApprovalService"]
            EV["RuleBasedEvaluator<br/>keyword rules"]
            S4 --> EV
        end

        subgraph Data["Repositories (Spring Data JPA / Hibernate)"]
            R["16 repositories<br/>16 JPA entities"]
        end

        subgraph Cross["Cross-cutting"]
            X1["GlobalExceptionHandler<br/>uniform JSON errors"]
            X2["JwtUtil + StrictBcryptPasswordEncoder"]
            X3["Typed configuration<br/>(env-var driven)"]
        end

        RULES --> Web --> Svc --> Data
    end

    DB[("MySQL 8<br/>16 tables")]
    FW["Flyway<br/>V1 schema, V2 sample data"]

    UI -- "fetch() JSON + Authorization: Bearer" --> CORS
    Data -- "JDBC" --> DB
    FW -- "migrates at startup" --> DB
```

**Request flow.** The browser calls the JSON API with `Authorization: Bearer <jwt>`. `JwtAuthFilter` verifies the token, then loads the user and role **from MySQL** for that request. URL rules and `@PreAuthorize` decide access, the controller delegates to a service, the service applies business rules inside a transaction, repositories talk to MySQL, and `GlobalExceptionHandler` turns any failure into one consistent JSON error shape.

**Design choices.** Controllers contain no business logic; entities are never returned from the API (DTOs only); Flyway owns the schema while Hibernate only validates it.

---

## 7. Application Workflow

### 7.1 Student registration and login

```mermaid
sequenceDiagram
    actor S as Student
    participant UI as Frontend
    participant API as Spring Boot API
    participant DB as MySQL

    S->>UI: Fill the student sign-up form
    UI->>API: POST /api/auth/register/student
    API->>API: Validate input and password policy
    API->>DB: Save user (BCrypt hash) and student profile (one transaction)
    API-->>UI: 201 Created (no password or hash returned)
    S->>UI: Log in
    UI->>API: POST /api/auth/login
    API->>DB: Load user, verify password with BCrypt
    API-->>UI: 200 {token, expiresInSeconds, user}
    UI->>UI: Keep JWT in sessionStorage, open student dashboard
```

### 7.2 Recruiter registration, admin approval and job posting

```mermaid
sequenceDiagram
    actor R as Recruiter
    actor A as Admin
    participant API as Spring Boot API
    participant DB as MySQL

    R->>API: POST /api/auth/register/recruiter (with company details)
    API->>DB: Save user, recruiter (approved = false), company (linked or new, unverified)
    R->>API: POST /api/recruiter/jobs
    API-->>R: 403 (not approved yet)
    A->>API: GET /api/admin/recruiters/pending
    A->>API: PATCH /api/admin/recruiters/{id}/approval {"approved": true}
    API->>DB: approved = true
    R->>API: POST /api/recruiter/jobs
    API->>DB: Save job (OPEN) for the recruiter's company
    API-->>R: 201 Created
```

Rejecting a recruiter (`{"approved": false}`) also **disables their login**; approving again re-enables it.

### 7.3 Job searching, applying and status tracking

```mermaid
sequenceDiagram
    actor S as Student
    actor R as Recruiter
    participant API as Spring Boot API
    participant DB as MySQL

    S->>API: GET /api/jobs?q=java&page=0&size=9
    API-->>S: Open jobs, newest first
    S->>API: POST /api/student/applications {"jobId": 1}
    API->>API: Check open, deadline, minimum CGPA, eligible branch, duplicate
    API->>DB: Save application (APPLIED)
    API-->>S: 201 Created
    R->>API: GET /api/recruiter/jobs/{id}/applications
    R->>API: PATCH /api/recruiter/applications/{id}/status {"status": "SHORTLISTED", "remarks": "..."}
    API->>DB: Update status, remarks, updated_by
    S->>API: GET /api/student/applications
    API-->>S: Status and remarks
```

Recruiters and admins can set an application to `UNDER_REVIEW`, `SHORTLISTED`, `INTERVIEW_SCHEDULED`, `SELECTED` or `REJECTED`. `APPLIED` is the starting state. `WITHDRAWN` exists in the enum, but no endpoint sets it yet.

### 7.4 Mock interview and evaluation

```mermaid
sequenceDiagram
    actor S as Student
    participant UI as Frontend
    participant API as Spring Boot API
    participant EV as RuleBasedEvaluator
    participant DB as MySQL

    S->>UI: Choose category and number of questions
    UI->>API: POST /api/student/interviews
    API->>DB: Pick random active questions, save session (IN_PROGRESS) and empty answer rows
    API-->>UI: Questions + remainingSeconds (no keywords or model answers)
    UI->>UI: Countdown timer, auto-submit at zero
    S->>UI: Type answers and submit
    UI->>API: POST /api/student/interviews/{id}/submit
    API->>API: Reject if time is over (interview becomes EXPIRED)
    API->>EV: Score each answer
    API->>DB: Save answers, one evaluation per answer, overall score and feedback (COMPLETED)
    API-->>UI: Overall score, feedback, per-question breakdown, model answers
```

**Scoring rubric (100 points per answer, fully deterministic):**

| Component | Points | How it is computed |
|---|:---:|---|
| Keyword coverage | 50 | Share of the question's expected keywords found in the answer |
| Completeness | 20 | Answer length compared with about 60% of the model answer (minimum 15 words) |
| Clarity | 15 | Sensible sentence length (half) and not too repetitive (half) |
| Time | 15 | Full points within the suggested time limit, falling linearly to 0 at twice the limit |

A blank answer scores 0. The feedback lists the keywords that were **covered** and **missing**, plus short advice. The overall score is the average over all questions in the session (unanswered ones count as 0), with a performance band and a list of weak categories (below 60%).

Interview time allowed is the sum of the question time limits (rounded up to whole minutes, at least 5), plus 60 seconds of grace on the server.

---

## 8. Database Design

The schema is created by **Flyway** (`V1__create_schema.sql`) and populated with **safe sample data** (`V2__seed_sample_data.sql`). Hibernate runs with `ddl-auto=validate`, so it only checks that entities match the schema.

```mermaid
erDiagram
    USERS ||--o| STUDENTS : "has profile"
    USERS ||--o| RECRUITERS : "has profile"
    COMPANIES ||--o{ RECRUITERS : employs
    COMPANIES ||--o{ JOBS : offers
    USERS ||--o{ JOBS : "posted by"
    STUDENTS ||--o{ APPLICATIONS : submits
    JOBS ||--o{ APPLICATIONS : receives
    USERS |o--o{ APPLICATIONS : "last updated by"
    STUDENTS ||--o{ MOCK_INTERVIEWS : attends
    USERS |o--o{ MOCK_INTERVIEWS : "scheduled by (nullable)"
    MOCK_INTERVIEWS ||--o{ INTERVIEW_ANSWERS : contains
    INTERVIEW_QUESTIONS ||--o{ INTERVIEW_ANSWERS : "asked in"
    INTERVIEW_ANSWERS ||--o| EVALUATIONS : "scored by"
    USERS |o--o{ EVALUATIONS : "evaluator (nullable)"
    STUDENTS ||--o{ STUDENT_SKILLS : has
    SKILLS ||--o{ STUDENT_SKILLS : "is in"
    JOBS ||--o{ JOB_SKILLS : requires
    SKILLS ||--o{ JOB_SKILLS : "is in"
    STUDENTS ||--o{ STUDENT_EDUCATION : has
    STUDENTS ||--o{ STUDENT_PROJECTS : has
    USERS ||--o{ NOTIFICATIONS : receives

    USERS {
        bigint id PK
        string email UK
        string password_hash
        string role "STUDENT, RECRUITER, ADMIN"
        boolean enabled
    }
    STUDENTS {
        bigint id PK
        bigint user_id FK, UK
        string roll_no UK
        string branch
        decimal cgpa "0 to 10"
        int graduation_year
    }
    RECRUITERS {
        bigint id PK
        bigint user_id FK, UK
        bigint company_id FK
        boolean approved
    }
    JOBS {
        bigint id PK
        bigint company_id FK
        bigint posted_by_user_id FK
        string job_type
        decimal min_cgpa
        string eligible_branches
        date deadline
        string status "OPEN, CLOSED"
    }
    APPLICATIONS {
        bigint id PK
        bigint student_id FK
        bigint job_id FK
        string status
        string remarks
    }
    MOCK_INTERVIEWS {
        bigint id PK
        bigint student_id FK
        string interview_type
        string status
        decimal overall_score
    }
    EVALUATIONS {
        bigint id PK
        bigint answer_id FK, UK
        decimal keyword_score
        decimal total_score
        string feedback
    }
```

### Tables

| Table | Purpose |
|---|---|
| `users` | Login identity: email (unique), BCrypt hash, role, enabled flag |
| `students` | Student profile, one-to-one with `users` (roll number unique, CGPA constrained to 0-10) |
| `recruiters` | Recruiter profile, one-to-one with `users`, many-to-one with `companies`, `approved` flag |
| `companies` | Hiring organisations (name unique, `verified` flag) |
| `jobs` | Job openings with eligibility criteria, deadline and status |
| `applications` | A student's application to a job; **unique (student, job)** prevents duplicates |
| `interview_questions` | Question bank: category, difficulty, model answer, expected keywords, time limit |
| `mock_interviews` | One interview session: type, status, timing, overall score and feedback |
| `interview_answers` | One row per question in a session, with the student's answer; unique (interview, question) |
| `evaluations` | Rubric score of one answer (keyword, completeness, clarity, time, total, feedback) |
| `skills`, `student_skills`, `job_skills` | Skill catalogue and its many-to-many links *(schema, entities and repositories exist; no API or UI uses them yet)* |
| `student_education`, `student_projects` | Student education and project records *(schema and entities exist; no API or UI uses them yet)* |
| `notifications` | In-app notification records *(schema and entity exist; nothing creates or shows notifications yet)* |

**Integrity:** primary and foreign keys, unique constraints (email, roll number, company name, one application per student and job), `CHECK` constraints (role, status and type values, CGPA 0-10, score ranges) and indexes on lookup columns. The `@Entity` classes map enums as strings, use lazy associations, and expose DTOs (never entities) through the API.

**Sample data** (`V2`): 6 sample users, 3 companies, 3 students, 2 recruiters (one approved, one pending), 16 skills, 4 jobs, 17 interview questions (Java 5, SQL 3, DBMS 3, OOP 3, HR 3), 1 application and 1 notification. All emails use the reserved `.test` domain and **the sample accounts cannot log in** because their password hashes are deliberate placeholders. Register your own users to try the app.

---

## 9. Project Structure

```text
PlaceMate-Smart-Placement-Portal/
├── pom.xml                              # Maven build (Java 21, Spring Boot 3.5)
├── mvnw / mvnw.cmd / .mvn/wrapper/      # Maven Wrapper: no Maven install needed
├── scripts/
│   ├── start-demo.ps1                   # Windows launcher: asks for secrets, starts the app
│   └── mysql-setup.sql                  # Creates the database and user (placeholder password)
├── docs/screenshots/                    # README screenshots
└── src/
    ├── main/
    │   ├── java/com/placemate/
    │   │   ├── PlaceMateApplication.java
    │   │   ├── config/                  # SecurityConfig and typed properties (JWT, CORS, admin)
    │   │   ├── controller/              # REST controllers (HTTP only)
    │   │   ├── dto/request|response/    # API contracts; entities are never exposed
    │   │   ├── entity/ (+ enums/)       # 16 JPA entities, composite keys and enums
    │   │   ├── evaluation/              # RuleBasedEvaluator (keyword scoring)
    │   │   ├── exception/               # GlobalExceptionHandler and API exceptions
    │   │   ├── repository/              # Spring Data JPA repositories
    │   │   ├── security/                # JwtUtil, JwtAuthFilter, SecurityGuard, admin bootstrap ...
    │   │   ├── service/ (+ impl/)       # Business logic
    │   │   └── validation/              # Password policy and custom constraints
    │   └── resources/
    │       ├── application.yml          # Environment-variable driven configuration
    │       ├── db/migration/            # V1__create_schema.sql, V2__seed_sample_data.sql
    │       └── static/                  # index / student / recruiter / admin pages, css/, js/
    └── test/
        ├── java/com/placemate/          # Unit, MockMvc integration and persistence tests
        └── resources/application-h2.yml # Isolated H2 test profile
```

---

## 10. API Documentation

**Base URL:** `http://localhost:8080`. All requests and responses are JSON.
**Authentication:** send `Authorization: Bearer <token>` (obtained from `POST /api/auth/login`).
**Lists** return `{content, page, size, totalElements, totalPages}`; use `?page=0&size=10` (maximum page size 50).

### 10.1 Health and authentication

| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET | `/api/health` | Public | Application and database status (503 if the database is down) |
| POST | `/api/auth/register/student` | Public | Create a student account (201) |
| POST | `/api/auth/register/recruiter` | Public | Create a recruiter account, not approved yet (201) |
| POST | `/api/auth/login` | Public | Returns `{token, tokenType, expiresInSeconds, user}` |
| GET | `/api/auth/me` | Any logged-in user | Current profile (recruiters include `approved`) |
| PUT | `/api/auth/change-password` | Any logged-in user | Change password (current password required) |

### 10.2 Jobs

| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET | `/api/jobs?q=&page=&size=` | Any logged-in user | Open jobs, newest first, optional title search |
| GET | `/api/jobs/{id}` | Any logged-in user | Job details (closed jobs return 404 to students) |

### 10.3 Student

| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/api/student/applications` | Student | Apply `{ "jobId": 1 }` (409 if already applied, 400 if ineligible or closed) |
| GET | `/api/student/applications` | Student | Own applications with status and remarks |
| POST | `/api/student/interviews` | Student | Start an interview `{ "category": "JAVA", "count": 5 }`; the body is optional |
| GET | `/api/student/interviews` | Student | Own interview history |
| GET | `/api/student/interviews/{id}` | Student | Session details or final result (own sessions only) |
| POST | `/api/student/interviews/{id}/submit` | Student | Submit all answers and receive the evaluation |

### 10.4 Recruiter (approved recruiters only)

| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/api/recruiter/jobs` | Approved recruiter | Create a job for the recruiter's company (201) |
| PUT | `/api/recruiter/jobs/{id}` | Approved recruiter | Update an own job (including `status`: `OPEN` / `CLOSED`) |
| GET | `/api/recruiter/jobs` | Approved recruiter | Own jobs |
| GET | `/api/recruiter/jobs/{id}/applications` | Approved recruiter | Applicants of an own job |
| PATCH | `/api/recruiter/applications/{id}/status` | Approved recruiter | Set status and optional remarks |

### 10.5 Administrator

| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET | `/api/admin/recruiters/pending` | Admin | Recruiters waiting for a decision |
| PATCH | `/api/admin/recruiters/{id}/approval` | Admin | `{ "approved": true }` approves; `false` rejects and disables the login |
| GET | `/api/admin/companies` | Admin | Companies for the job form |
| POST | `/api/admin/jobs` | Admin | Create a job for a company (`companyId` required) |
| PUT | `/api/admin/jobs/{id}` | Admin | Update any job |
| GET | `/api/admin/jobs` | Admin | All jobs |
| GET | `/api/admin/applications?jobId=` | Admin | All applications, optionally for one job |
| PATCH | `/api/admin/applications/{id}/status` | Admin | Set the status of any application |

### 10.6 Examples

```jsonc
// POST /api/auth/register/student
{
  "fullName": "Asha Rao", "email": "asha@example.com", "password": "<a strong password>",
  "phone": "9876543210", "rollNo": "CS2022/014", "branch": "Computer Science",
  "cgpa": 8.4, "graduationYear": 2026
}

// POST /api/recruiter/jobs
{
  "title": "Junior Java Developer", "description": "Build REST services with Spring Boot.",
  "location": "Bengaluru", "jobType": "FULL_TIME", "salaryMin": 500000, "salaryMax": 800000,
  "minCgpa": 7.0, "eligibleBranches": "Computer Science,Information Technology",
  "deadline": "2027-12-31"
}

// POST /api/student/interviews/{id}/submit
{ "answers": [ { "questionId": 3, "answerText": "A primary key uniquely identifies ...", "timeTakenSec": 60 } ] }
```

Calling the API from PowerShell:

```powershell
$body  = @{ email = "asha@example.com"; password = "<your password>" } | ConvertTo-Json
$login = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/login -ContentType "application/json" -Body $body
Invoke-RestMethod -Uri "http://localhost:8080/api/jobs?size=5" -Headers @{ Authorization = "Bearer $($login.token)" }
```

### 10.7 Error format

Every error uses the same JSON shape and never contains stack traces, SQL or secrets:

```json
{
  "timestamp": "2026-12-03T07:08:33.105Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/auth/register/student",
  "fieldErrors": [ { "field": "password", "message": "Password must contain at least one digit" } ]
}
```

| Status | Meaning |
|---|---|
| 400 | Invalid input or a business rule (for example: ineligible CGPA, closed job, wrong current password) |
| 401 | Missing, invalid or expired token, wrong credentials, or disabled account |
| 403 | Authenticated but not allowed (wrong role, or recruiter not approved) |
| 404 | Not found, including resources owned by someone else |
| 409 | Duplicate (email, roll number, application) |
| 500 | Unexpected error: generic message plus an `errorId` that matches the server log |

---

## 11. Installation and Prerequisites

| Requirement | Version | Notes |
|---|---|---|
| **JDK** | 21 | Required. The build targets Java 21. |
| **MySQL Server** | 8.0 | The application always runs on MySQL |
| **Git** | any recent | To clone the repository |
| **Maven** | not needed | The Maven Wrapper (`mvnw`) downloads Maven 3.9.9 on first use |

```powershell
git clone https://github.com/shreyasiddesh/PlaceMate-Smart-Placement-Portal.git
cd PlaceMate-Smart-Placement-Portal
```

> **JAVA_HOME:** the Maven Wrapper uses `JAVA_HOME`. If it points to an older JDK, set it for the current PowerShell session:
> `$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"` (adjust to your JDK 21 folder).

---

## 12. MySQL Database Configuration

1. Make sure the MySQL service is running.
2. Copy the setup script to a **local, git-ignored** file and put your own password in the copy. `scripts/mysql-setup.sql` only contains the placeholder `CHANGE_ME_STRONG_PASSWORD`; never commit a real password.
   ```powershell
   Copy-Item scripts\mysql-setup.sql scripts\mysql-setup.local.sql
   notepad scripts\mysql-setup.local.sql      # replace CHANGE_ME_STRONG_PASSWORD with your own password
   ```
3. Run it once as a MySQL administrator (you will be prompted for the admin password):
   ```powershell
   & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p -e "source scripts/mysql-setup.local.sql"
   ```
   This creates the database `placemate_db` and the user `placemate_user` with access to that database only.
4. Use the same password in the `DB_PASSWORD` environment variable (next section).

**Flyway creates all tables and the sample data automatically on the first start**; there is nothing else to import.

---

## 13. Environment Variables

All secrets come from environment variables; none are stored in the repository.

| Variable | Required | Default | Description |
|---|:---:|---|---|
| `DB_PASSWORD` | **yes** | none | Password of the MySQL user |
| `DB_USERNAME` | recommended | `root` | MySQL user (`placemate_user` if you used the setup script) |
| `JWT_SECRET` | **yes** | none | Base64 text that decodes to at least 32 bytes. The app refuses to start with a missing or weak value. |
| `ADMIN_PASSWORD` | first start | none | Activates the seeded admin `admin@placemate.test`. Must satisfy the password policy. It is applied **once**; later restarts never overwrite an existing admin password. |
| `ADMIN_EMAIL` | no | `admin@placemate.test` | Email of the admin account |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | no | `localhost` / `3306` / `placemate_db` | Database location |
| `SERVER_PORT` | no | `8080` | HTTP port |
| `JWT_EXPIRATION_MINUTES` | no | `60` | Token lifetime (1 to 1440) |
| `CORS_ALLOWED_ORIGINS` | no | local dev origins | Comma-separated browser origins allowed to call the API (`*` is rejected) |

Generate a `JWT_SECRET` in PowerShell:

```powershell
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

---

## 14. Running the Application on Windows

### Option A: launcher script (recommended)

```powershell
cd PlaceMate-Smart-Placement-Portal
powershell -ExecutionPolicy Bypass -File scripts\start-demo.ps1
```

The script uses JDK 21 when installed in the default location, asks for your MySQL password (and the admin password, press Enter to skip), generates a fresh `JWT_SECRET` for the run (restarting logs everyone out) and starts the app. Nothing is written to disk.

### Option B: manual

```powershell
$env:JAVA_HOME      = "C:\Program Files\Java\jdk-21.0.10"
$env:DB_USERNAME    = "placemate_user"
$env:DB_PASSWORD    = "<your MySQL password>"
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
$env:JWT_SECRET     = [Convert]::ToBase64String($b)
$env:ADMIN_PASSWORD = "<a strong admin password>"     # needed once

.\mvnw.cmd spring-boot:run
```

To run the packaged jar instead: `.\mvnw.cmd clean package`, then `java -jar target\placemate-0.1.0-SNAPSHOT.jar` (with the same environment variables set).

### Open the application

**http://localhost:8080** (health check: http://localhost:8080/api/health)

### Try it in about two minutes

1. Open the site, use **Student sign up**, then log in.
2. In a second browser profile or private window, use **Recruiter sign up** and log in. You will see the *waiting for approval* banner.
3. In a third window, log in as `admin@placemate.test` with your `ADMIN_PASSWORD`, open **Recruiter approvals** and approve the new recruiter.
4. As the recruiter, reload, open **Post a job** and publish a job (use a branch your student has and a minimum CGPA below the student's).
5. As the student, search for the job and **Apply**, then open **My applications**.
6. As the recruiter, open **Applicants** and set the status to *Shortlisted*; the student sees it immediately.
7. As the student, open **Mock interview**, start one, answer, submit and read the score and feedback.

---

## 15. Testing

```powershell
# Everything on H2 (the 18 MySQL persistence tests are skipped without DB_PASSWORD)
.\mvnw.cmd clean install

# Everything including the real-MySQL persistence tests
$env:DB_USERNAME = "placemate_user"; $env:DB_PASSWORD = "<your MySQL password>"
.\mvnw.cmd clean install
```

**Verified result of the latest full build with MySQL enabled: `Tests run: 278, Failures: 0, Errors: 0, Skipped: 0` (BUILD SUCCESS).**

| Test area | Tests | What it covers |
|---|:---:|---|
| Security integration | 31 | Roles, expired and tampered tokens, disabled users, DB role wins over the token, CORS, statelessness |
| Auth API integration | 28 | Registration, duplicates, login, `/me`, password change, recruiter approval and rejection |
| Auth service (Mockito) | 24 | Registration, login ordering, password change, timing equalisation |
| Exception handling | 27 | Uniform error JSON, no leaked internals (23 unit and 4 integration tests) |
| Jobs, applications and interviews (integration) | 12 | The demo flows, ownership rules, eligibility, late submission |
| Password policy | 27 | Length, character classes, 72-byte UTF-8 limit, email-name rule |
| Request and response DTOs | 21 | Validation rules and no-secret serialisation |
| JWT utility | 20 | Create, verify, expiry boundary, forgery, unsigned tokens |
| Persistence (H2 and MySQL) | 36 | Mappings, Flyway, constraints, foreign keys: 18 on H2 and 18 on real MySQL |
| Rule-based evaluator | 10 | Scoring rules and feedback |
| Configuration, admin bootstrap, encoder, user details, guard, frontend, health | 42 | Fail-fast configuration, admin bootstrap, 72-byte BCrypt protection, static pages and CSP checks |

**Test environments.** The MockMvc integration tests run against an isolated in-memory **H2** database (MySQL compatibility mode, same Flyway migrations). The persistence tests run on **both** H2 and the real MySQL server. The application itself always runs on MySQL.

**Manual end-to-end checks.** The six demo flows were also run against the packaged application on MySQL, both over HTTP and through the real UI in headless Chrome. Those browser checks used a throw-away script that is **not** part of this repository.

---

## 16. Security Features

| Area | Implementation |
|---|---|
| **Password storage** | BCrypt through a strict encoder that **refuses passwords over 72 bytes** (plain BCrypt silently truncates them, which would let a longer string match). Plain-text passwords are never stored or logged. |
| **Password policy** | 8-64 characters, upper and lower case, digit, special character, no whitespace, within 72 UTF-8 bytes, and must not contain the email name |
| **JWT** | HS256 with a key from the environment (at least 32 bytes). Signature, expiry, issuer and subject are verified; unsigned (`alg=none`) and expiry-less tokens are rejected. |
| **Authorization source of truth** | Role and enabled flag are loaded **from the database on every request**. A disabled user's old token stops working immediately, and a role in a token cannot grant access. |
| **Role-based access** | URL rules (`/api/student/**`, `/api/recruiter/**`, `/api/admin/**`) plus method-level `@PreAuthorize`; `@RequiresApprovedRecruiter` guards job management |
| **Login hardening** | The same generic error for unknown email and wrong password; a dummy BCrypt check equalises timing; the disabled-account message is shown only after a correct password |
| **No public admin signup** | Admins cannot register; the role is chosen by the endpoint, never by the request body |
| **Stateless sessions** | No server sessions or cookies; CSRF protection is disabled because there are no cookie sessions |
| **CORS** | Explicit origin allow-list from configuration; the wildcard is rejected at startup |
| **Frontend hardening** | Strict Content-Security-Policy (no inline scripts or styles), all user text rendered as text nodes (no `innerHTML`), token kept in `sessionStorage` |
| **Error handling** | One JSON error format; internal details, SQL and stack traces are never returned |
| **Input validation** | Bean Validation on every request body; ownership checks return 404 for other users' resources |
| **Secrets** | Passwords, the JWT secret and the admin password come only from environment variables; `.gitignore` excludes env files, keys, logs and local configuration |

---

## 17. Screenshots

Captured from the running application (MySQL backend) with throw-away test data.

| Student: browse and apply | Student: application status |
|---|---|
| ![Student job search](docs/screenshots/01-student-jobs.png) | ![Student applications](docs/screenshots/02-student-applications.png) |

| Student: timed mock interview | Student: evaluation result |
|---|---|
| ![Mock interview in progress](docs/screenshots/03-mock-interview.png) | ![Interview results](docs/screenshots/04-interview-results.png) |

| Recruiter dashboard | Admin: recruiter approvals |
|---|---|
| ![Recruiter dashboard](docs/screenshots/05-recruiter-dashboard.png) | ![Admin approvals](docs/screenshots/06-admin-approvals.png) |

> The sample interview shows a 100% score because the test answer deliberately contained the expected keywords. That is how the keyword-based scoring works (see [Current Limitations](#18-current-limitations)).

---

## 18. Current Limitations

This is an MVP. These are known gaps in the current implementation:

- **Rule-based scoring only.** Mock interviews are scored by keyword matching and simple length and timing rules. It cannot judge the meaning or correctness of an answer, and keyword-stuffed answers score highly. There is no AI or external evaluation.
- **Tokens cannot be revoked.** There are no refresh tokens; logout is client-side only, and changing a password does not invalidate tokens issued earlier (they expire after 60 minutes).
- **No student profile features in the UI or API yet.** Skills, education, projects and resume upload are not available (the tables exist but are unused).
- **Question bank is managed through the database only.** There is no admin screen or API for questions, and admins cannot yet schedule interviews for students.
- **No reports or analytics,** no notifications (the table exists but nothing uses it), and no e-mail.
- **Rejecting a recruiter disables their login.** There is no separate "rejected" state, and re-approving re-enables the account.
- **Anyone can register under an existing company's name;** the admin approval step is the only control.
- **No rate limiting, account lockout, e-mail verification or password reset.** Registration reveals whether an email is already registered.
- **No withdraw-application feature,** although the status exists in the data model.
- **Some small lists are not paginated** in the UI (recruiter approvals, interview history).
- **No Docker, CI/CD or OpenAPI/Swagger documentation yet,** and no automated browser (UI) tests in the repository.

---

## 19. Future Enhancements

Ideas that are **not implemented yet**:

- [ ] Student profile management: skills, education, projects and resume upload with secure validation
- [ ] Skill-based job matching and applicant filtering
- [ ] Admin tools: question-bank management, scheduling interviews, user management, placement reports and analytics
- [ ] Notifications (in-app first, then e-mail) for status changes and interview results
- [ ] Token revocation, refresh tokens and password reset
- [ ] Rate limiting and account lockout
- [ ] A more capable answer-evaluation engine (still explainable), for example semantic matching
- [ ] OpenAPI/Swagger docs, Docker Compose setup, CI pipeline and automated browser tests

---

## 20. Contributing

Contributions are welcome.

1. **Fork** the repository and create a branch: `git checkout -b feature/your-feature`.
2. Make your change following the existing layering (controller, service, repository, DTOs) and keep business logic out of controllers.
3. Add or update tests, and run the whole suite: `.\mvnw.cmd clean install` (set `DB_USERNAME` and `DB_PASSWORD` to include the MySQL tests).
4. **Never commit secrets.** Passwords, JWT secrets and local configuration belong in environment variables or git-ignored files.
5. Open a **pull request** that explains what changed and why.

Please open an issue first for larger changes so the approach can be discussed.

---

## 21. License

This project is released under the **MIT License**. See the [LICENSE](LICENSE) file for the full text.

---

<div align="center">

**PlaceMate** is an academic project built to demonstrate a complete, secure and tested Java full-stack application.

</div>
