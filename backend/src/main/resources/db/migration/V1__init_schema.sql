-- =====================================================================
-- StageFlow — V1 initial schema (MySQL 8.4 LTS, InnoDB, utf8mb4)
-- All timestamps are stored in UTC (DATETIME(6)); the JVM and Hibernate
-- are configured with hibernate.jdbc.time_zone=UTC.
-- Enum-like columns are VARCHAR + CHECK constraints (readable, easy to
-- extend with a migration, and enforced by MySQL >= 8.0.16).
-- =====================================================================

-- ---------------------------------------------------------------------
-- Identity & access
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    email           VARCHAR(190) NOT NULL,
    password_hash   VARCHAR(100) NOT NULL,
    full_name       VARCHAR(120) NOT NULL,
    role            VARCHAR(20)  NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    last_login_at   DATETIME(6)  NULL,
    created_at      DATETIME(6)  NOT NULL,
    updated_at      DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('STUDENT', 'RECRUITER', 'ADMIN')),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'SUSPENDED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_users_role_status ON users (role, status);

-- Opaque refresh tokens; only a SHA-256 hash is stored.
-- family_id groups a chain of rotated tokens to detect reuse.
CREATE TABLE refresh_tokens (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    user_id     BIGINT      NOT NULL,
    token_hash  CHAR(64)    NOT NULL,
    family_id   CHAR(36)    NOT NULL,
    expires_at  DATETIME(6) NOT NULL,
    revoked_at  DATETIME(6) NULL,
    created_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX ix_refresh_tokens_family ON refresh_tokens (family_id);

-- ---------------------------------------------------------------------
-- Reference data
-- ---------------------------------------------------------------------
CREATE TABLE categories (
    id    BIGINT      NOT NULL AUTO_INCREMENT,
    name  VARCHAR(80) NOT NULL,
    slug  VARCHAR(80) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_categories_name UNIQUE (name),
    CONSTRAINT uk_categories_slug UNIQUE (slug)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE skills (
    id      BIGINT      NOT NULL AUTO_INCREMENT,
    name    VARCHAR(60) NOT NULL,
    slug    VARCHAR(60) NOT NULL,
    family  VARCHAR(30) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_skills_name UNIQUE (name),
    CONSTRAINT uk_skills_slug UNIQUE (slug),
    CONSTRAINT ck_skills_family CHECK (family IN ('FRONTEND', 'BACKEND', 'DATA_AI', 'DEVOPS_CLOUD', 'MOBILE', 'DESIGN', 'SECURITY', 'BUSINESS', 'EMBEDDED', 'SOFT_SKILL'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------
-- Companies & recruiters
-- ---------------------------------------------------------------------
CREATE TABLE companies (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    name         VARCHAR(120)  NOT NULL,
    slug         VARCHAR(140)  NOT NULL,
    sector       VARCHAR(80)   NULL,
    size_range   VARCHAR(20)   NULL,
    website      VARCHAR(255)  NULL,
    city         VARCHAR(80)   NULL,
    tagline      VARCHAR(160)  NULL,
    description  TEXT          NULL,
    culture      TEXT          NULL,
    benefits     TEXT          NULL,
    linkedin_url VARCHAR(255)  NULL,
    brand_color  VARCHAR(7)    NULL,
    verified     BOOLEAN       NOT NULL DEFAULT FALSE,
    verified_at  DATETIME(6)   NULL,
    created_at   DATETIME(6)   NOT NULL,
    updated_at   DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_companies_slug UNIQUE (slug),
    CONSTRAINT ck_companies_size CHECK (size_range IS NULL OR size_range IN ('1-10', '11-50', '51-200', '201-1000', '1000+'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- A recruiter belongs to exactly one company (uk on user_id);
-- a company can have many recruiters.
CREATE TABLE company_members (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    company_id  BIGINT      NOT NULL,
    user_id     BIGINT      NOT NULL,
    member_role VARCHAR(20) NOT NULL,
    job_title   VARCHAR(100) NULL,
    joined_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_company_members_user UNIQUE (user_id),
    CONSTRAINT fk_company_members_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE,
    CONSTRAINT fk_company_members_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_company_members_role CHECK (member_role IN ('OWNER', 'MEMBER'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------
-- Students
-- ---------------------------------------------------------------------
CREATE TABLE student_profiles (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    user_id             BIGINT        NOT NULL,
    headline            VARCHAR(160)  NULL,
    bio                 TEXT          NULL,
    university          VARCHAR(160)  NULL,
    degree              VARCHAR(160)  NULL,
    study_level         VARCHAR(20)   NULL,
    domain_category_id  BIGINT        NULL,
    city                VARCHAR(80)   NULL,
    linkedin_url        VARCHAR(255)  NULL,
    github_url          VARCHAR(255)  NULL,
    portfolio_url       VARCHAR(255)  NULL,
    available_from      DATE          NULL,
    preferred_work_mode VARCHAR(20)   NULL,
    preferred_type      VARCHAR(20)   NULL,
    preferred_cities    VARCHAR(255)  NULL,
    languages           VARCHAR(255)  NULL,
    public_profile      BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at          DATETIME(6)   NOT NULL,
    updated_at          DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_student_profiles_user UNIQUE (user_id),
    CONSTRAINT fk_student_profiles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_student_profiles_domain FOREIGN KEY (domain_category_id) REFERENCES categories (id) ON DELETE SET NULL,
    CONSTRAINT ck_student_level CHECK (study_level IS NULL OR study_level IN ('BAC_2', 'BAC_3', 'BAC_4', 'BAC_5')),
    CONSTRAINT ck_student_work_mode CHECK (preferred_work_mode IS NULL OR preferred_work_mode IN ('ONSITE', 'HYBRID', 'REMOTE', 'ANY')),
    CONSTRAINT ck_student_type CHECK (preferred_type IS NULL OR preferred_type IN ('PFE', 'PFA', 'INITIATION', 'SUMMER', 'ANY'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Association entity (not a plain @ManyToMany) because it carries data: level.
CREATE TABLE student_skills (
    id                 BIGINT  NOT NULL AUTO_INCREMENT,
    student_profile_id BIGINT  NOT NULL,
    skill_id           BIGINT  NOT NULL,
    level              INT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_student_skills UNIQUE (student_profile_id, skill_id),
    CONSTRAINT fk_student_skills_profile FOREIGN KEY (student_profile_id) REFERENCES student_profiles (id) ON DELETE CASCADE,
    CONSTRAINT fk_student_skills_skill FOREIGN KEY (skill_id) REFERENCES skills (id) ON DELETE CASCADE,
    CONSTRAINT ck_student_skills_level CHECK (level BETWEEN 1 AND 5)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE resumes (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    student_profile_id BIGINT       NOT NULL,
    label              VARCHAR(80)  NOT NULL,
    original_filename  VARCHAR(200) NOT NULL,
    storage_key        CHAR(36)     NOT NULL,
    size_bytes         BIGINT       NOT NULL,
    uploaded_at        DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_resumes_storage_key UNIQUE (storage_key),
    CONSTRAINT fk_resumes_profile FOREIGN KEY (student_profile_id) REFERENCES student_profiles (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------
-- Internship offers
-- ---------------------------------------------------------------------
CREATE TABLE internship_offers (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    company_id       BIGINT        NOT NULL,
    created_by_id    BIGINT        NOT NULL,
    category_id      BIGINT        NULL,
    title            VARCHAR(140)  NOT NULL,
    summary          VARCHAR(280)  NOT NULL,
    description      TEXT          NOT NULL,
    missions         TEXT          NULL,
    requirements     TEXT          NULL,
    city             VARCHAR(80)   NOT NULL,
    work_mode        VARCHAR(20)   NOT NULL,
    internship_type  VARCHAR(20)   NOT NULL,
    study_level      VARCHAR(20)   NOT NULL,
    duration_months  INT       NOT NULL,
    stipend_mad      INT           NULL,
    positions        INT      NOT NULL DEFAULT 1,
    start_date       DATE          NULL,
    deadline         DATE          NOT NULL,
    status           VARCHAR(20)   NOT NULL DEFAULT 'DRAFT',
    view_count       INT           NOT NULL DEFAULT 0,
    moderation_note  VARCHAR(500)  NULL,
    published_at     DATETIME(6)   NULL,
    created_at       DATETIME(6)   NOT NULL,
    updated_at       DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_offers_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT fk_offers_created_by FOREIGN KEY (created_by_id) REFERENCES users (id),
    CONSTRAINT fk_offers_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE SET NULL,
    CONSTRAINT ck_offers_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'PAUSED', 'CLOSED', 'EXPIRED', 'ARCHIVED')),
    CONSTRAINT ck_offers_work_mode CHECK (work_mode IN ('ONSITE', 'HYBRID', 'REMOTE')),
    CONSTRAINT ck_offers_type CHECK (internship_type IN ('PFE', 'PFA', 'INITIATION', 'SUMMER')),
    CONSTRAINT ck_offers_level CHECK (study_level IN ('ANY', 'BAC_2', 'BAC_3', 'BAC_4', 'BAC_5')),
    CONSTRAINT ck_offers_duration CHECK (duration_months BETWEEN 1 AND 12),
    CONSTRAINT ck_offers_stipend CHECK (stipend_mad IS NULL OR stipend_mad >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Search is always "status + deadline" first, then optional filters.
CREATE INDEX ix_offers_status_deadline ON internship_offers (status, deadline);
CREATE INDEX ix_offers_company_status ON internship_offers (company_id, status);
CREATE INDEX ix_offers_city ON internship_offers (city);
CREATE INDEX ix_offers_published_at ON internship_offers (published_at);

CREATE TABLE offer_skills (
    id        BIGINT  NOT NULL AUTO_INCREMENT,
    offer_id  BIGINT  NOT NULL,
    skill_id  BIGINT  NOT NULL,
    required  BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    CONSTRAINT uk_offer_skills UNIQUE (offer_id, skill_id),
    CONSTRAINT fk_offer_skills_offer FOREIGN KEY (offer_id) REFERENCES internship_offers (id) ON DELETE CASCADE,
    CONSTRAINT fk_offer_skills_skill FOREIGN KEY (skill_id) REFERENCES skills (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX ix_offer_skills_skill ON offer_skills (skill_id);

-- ---------------------------------------------------------------------
-- Applications
-- ---------------------------------------------------------------------
CREATE TABLE applications (
    id                         BIGINT       NOT NULL AUTO_INCREMENT,
    offer_id                   BIGINT       NOT NULL,
    student_profile_id         BIGINT       NOT NULL,
    status                     VARCHAR(30)  NOT NULL,
    cover_letter               TEXT         NULL,
    -- Snapshot of the resume actually sent (copied file, immutable)
    resume_original_filename   VARCHAR(200) NULL,
    resume_storage_key         CHAR(36)     NULL,
    match_score                INT      NULL,
    submitted_at               DATETIME(6)  NOT NULL,
    updated_at                 DATETIME(6)  NOT NULL,
    decided_at                 DATETIME(6)  NULL,
    PRIMARY KEY (id),
    -- Business rule BR-APP-01: a student applies at most once per offer.
    CONSTRAINT uk_applications_offer_student UNIQUE (offer_id, student_profile_id),
    CONSTRAINT fk_applications_offer FOREIGN KEY (offer_id) REFERENCES internship_offers (id),
    CONSTRAINT fk_applications_student FOREIGN KEY (student_profile_id) REFERENCES student_profiles (id) ON DELETE CASCADE,
    CONSTRAINT ck_applications_status CHECK (status IN ('SUBMITTED', 'UNDER_REVIEW', 'SHORTLISTED', 'INTERVIEW_SCHEDULED', 'ACCEPTED', 'REJECTED', 'WITHDRAWN')),
    CONSTRAINT ck_applications_score CHECK (match_score IS NULL OR match_score BETWEEN 0 AND 100)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX ix_applications_student_status ON applications (student_profile_id, status);
CREATE INDEX ix_applications_offer_status ON applications (offer_id, status);

-- Append-only audit trail of status changes (powers the timeline & funnel).
CREATE TABLE application_status_history (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    application_id BIGINT       NOT NULL,
    from_status    VARCHAR(30)  NULL,
    to_status      VARCHAR(30)  NOT NULL,
    changed_by_id  BIGINT       NULL,
    note           VARCHAR(500) NULL,
    changed_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_history_application FOREIGN KEY (application_id) REFERENCES applications (id) ON DELETE CASCADE,
    CONSTRAINT fk_history_user FOREIGN KEY (changed_by_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX ix_history_application ON application_status_history (application_id, changed_at);

-- Internal recruiter notes (never visible to students).
CREATE TABLE application_notes (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    application_id BIGINT      NOT NULL,
    author_id      BIGINT      NOT NULL,
    body           TEXT        NOT NULL,
    created_at     DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_notes_application FOREIGN KEY (application_id) REFERENCES applications (id) ON DELETE CASCADE,
    CONSTRAINT fk_notes_author FOREIGN KEY (author_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------
-- Favorites
-- ---------------------------------------------------------------------
CREATE TABLE favorites (
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    student_profile_id BIGINT      NOT NULL,
    offer_id           BIGINT      NOT NULL,
    created_at         DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_favorites UNIQUE (student_profile_id, offer_id),
    CONSTRAINT fk_favorites_profile FOREIGN KEY (student_profile_id) REFERENCES student_profiles (id) ON DELETE CASCADE,
    CONSTRAINT fk_favorites_offer FOREIGN KEY (offer_id) REFERENCES internship_offers (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------
-- Interviews
-- ---------------------------------------------------------------------
CREATE TABLE interviews (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    application_id    BIGINT        NOT NULL,
    created_by_id     BIGINT        NOT NULL,
    scheduled_at      DATETIME(6)   NOT NULL,
    duration_minutes  INT      NOT NULL,
    mode              VARCHAR(20)   NOT NULL,
    location          VARCHAR(255)  NULL,
    meeting_url       VARCHAR(500)  NULL,
    instructions      TEXT          NULL,
    internal_notes    TEXT          NULL,
    status            VARCHAR(30)   NOT NULL,
    student_message   VARCHAR(500)  NULL,
    created_at        DATETIME(6)   NOT NULL,
    updated_at        DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_interviews_application FOREIGN KEY (application_id) REFERENCES applications (id) ON DELETE CASCADE,
    CONSTRAINT fk_interviews_created_by FOREIGN KEY (created_by_id) REFERENCES users (id),
    CONSTRAINT ck_interviews_mode CHECK (mode IN ('ONLINE', 'ONSITE', 'PHONE')),
    CONSTRAINT ck_interviews_status CHECK (status IN ('PROPOSED', 'CONFIRMED', 'RESCHEDULE_REQUESTED', 'CANCELLED', 'COMPLETED')),
    CONSTRAINT ck_interviews_duration CHECK (duration_minutes BETWEEN 10 AND 480)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX ix_interviews_scheduled ON interviews (scheduled_at);

-- ---------------------------------------------------------------------
-- Notifications (persistent; the UI polls the unread counter)
-- ---------------------------------------------------------------------
CREATE TABLE notifications (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    recipient_id BIGINT       NOT NULL,
    type         VARCHAR(40)  NOT NULL,
    title        VARCHAR(160) NOT NULL,
    body         VARCHAR(500) NULL,
    link         VARCHAR(255) NULL,
    read_at      DATETIME(6)  NULL,
    created_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_notifications_recipient FOREIGN KEY (recipient_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX ix_notifications_recipient ON notifications (recipient_id, read_at, created_at);

-- ---------------------------------------------------------------------
-- Messaging — one conversation per application: this scopes who can talk
-- (the candidate and the recruiters of the offer's company) by design.
-- ---------------------------------------------------------------------
CREATE TABLE conversations (
    id                    BIGINT      NOT NULL AUTO_INCREMENT,
    application_id        BIGINT      NOT NULL,
    last_message_at       DATETIME(6) NULL,
    student_last_read_at  DATETIME(6) NULL,
    company_last_read_at  DATETIME(6) NULL,
    created_at            DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_conversations_application UNIQUE (application_id),
    CONSTRAINT fk_conversations_application FOREIGN KEY (application_id) REFERENCES applications (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE messages (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    conversation_id BIGINT      NOT NULL,
    sender_id       BIGINT      NOT NULL,
    body            TEXT        NOT NULL,
    sent_at         DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_messages_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id) ON DELETE CASCADE,
    CONSTRAINT fk_messages_sender FOREIGN KEY (sender_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX ix_messages_conversation ON messages (conversation_id, sent_at);

-- ---------------------------------------------------------------------
-- Moderation & audit
-- ---------------------------------------------------------------------
CREATE TABLE reports (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    reporter_id    BIGINT       NOT NULL,
    offer_id       BIGINT       NOT NULL,
    reason         VARCHAR(30)  NOT NULL,
    details        VARCHAR(1000) NULL,
    status         VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
    resolution     VARCHAR(500) NULL,
    resolved_by_id BIGINT       NULL,
    resolved_at    DATETIME(6)  NULL,
    created_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_reports_reporter FOREIGN KEY (reporter_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_reports_offer FOREIGN KEY (offer_id) REFERENCES internship_offers (id) ON DELETE CASCADE,
    CONSTRAINT fk_reports_resolved_by FOREIGN KEY (resolved_by_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_reports_reason CHECK (reason IN ('SCAM', 'MISLEADING', 'DISCRIMINATORY', 'INAPPROPRIATE', 'OTHER')),
    CONSTRAINT ck_reports_status CHECK (status IN ('OPEN', 'RESOLVED', 'DISMISSED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX ix_reports_status ON reports (status, created_at);

CREATE TABLE audit_logs (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    actor_id    BIGINT       NULL,
    action      VARCHAR(60)  NOT NULL,
    target_type VARCHAR(40)  NULL,
    target_id   BIGINT       NULL,
    details     VARCHAR(1000) NULL,
    created_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX ix_audit_created ON audit_logs (created_at);
