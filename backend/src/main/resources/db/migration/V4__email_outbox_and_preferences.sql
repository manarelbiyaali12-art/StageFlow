-- =====================================================================
-- V4 — E-mail delivery (transactional outbox) and notification preferences
-- =====================================================================

-- Transactional outbox: business code inserts the e-mail in the SAME transaction as the
-- business change; a scheduled dispatcher sends it afterwards with retries.
-- => no e-mail for a rolled-back action, no lost e-mail if SMTP is briefly down.
CREATE TABLE email_outbox (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    recipient_id    BIGINT       NULL,
    recipient_email VARCHAR(190) NOT NULL,
    category        VARCHAR(40)  NOT NULL,
    subject         VARCHAR(200) NOT NULL,
    body_text       TEXT         NOT NULL,
    body_html       MEDIUMTEXT   NOT NULL,
    -- Prevents duplicates (e.g. the reminder job running twice): one row per logical e-mail.
    dedup_key       VARCHAR(190) NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    attempts        INT          NOT NULL DEFAULT 0,
    last_error      VARCHAR(500) NULL,
    next_attempt_at DATETIME(6)  NOT NULL,
    created_at      DATETIME(6)  NOT NULL,
    sent_at         DATETIME(6)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_email_outbox_dedup UNIQUE (dedup_key),
    CONSTRAINT fk_email_outbox_recipient FOREIGN KEY (recipient_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_email_outbox_status CHECK (status IN ('PENDING', 'SENT', 'FAILED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX ix_email_outbox_due ON email_outbox (status, next_attempt_at);

-- One row per user, created lazily with defaults (absence of a row = defaults).
CREATE TABLE notification_preferences (
    user_id                  BIGINT      NOT NULL,
    email_application_updates BOOLEAN    NOT NULL DEFAULT TRUE,
    email_interviews          BOOLEAN    NOT NULL DEFAULT TRUE,
    email_messages            BOOLEAN    NOT NULL DEFAULT TRUE,
    email_weekly_digest       BOOLEAN    NOT NULL DEFAULT FALSE,
    updated_at                DATETIME(6) NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT fk_notification_preferences_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Interview reminder job (24 h before) needs a fast "upcoming and not reminded" lookup.
ALTER TABLE interviews ADD COLUMN reminder_sent_at DATETIME(6) NULL AFTER student_message;
CREATE INDEX ix_interviews_status_scheduled ON interviews (status, scheduled_at);
