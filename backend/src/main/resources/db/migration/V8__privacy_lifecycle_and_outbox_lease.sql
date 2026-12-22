-- =====================================================================
-- V8 — Personal-data lifecycle + e-mail outbox lease (StageFlow 1.2.0)
-- Additive only. V1..V7 are untouched (V7 may already be applied somewhere, so this is a separate migration).
-- =====================================================================

-- Account deletion with a grace period, then anonymisation (rows are kept, personal data is not).
ALTER TABLE users
    ADD COLUMN deletion_requested_at DATETIME(6) NULL,
    ADD COLUMN deletion_scheduled_at DATETIME(6) NULL,
    ADD COLUMN anonymized_at         DATETIME(6) NULL;
CREATE INDEX ix_users_deletion_due ON users (deletion_scheduled_at);

-- Outbox: a dispatcher "claims" an e-mail for a short lease before sending, so two dispatchers never send the same row at once.
ALTER TABLE email_outbox ADD COLUMN claimed_until DATETIME(6) NULL AFTER next_attempt_at;

-- New revocation reason for anonymised accounts (CHECK constraints of V3/V7 widened).
ALTER TABLE refresh_tokens DROP CHECK ck_refresh_tokens_reason;
ALTER TABLE refresh_tokens ADD CONSTRAINT ck_refresh_tokens_reason CHECK (revoke_reason IS NULL OR revoke_reason IN
    ('ROTATED', 'LOGOUT', 'REUSE_DETECTED', 'PASSWORD_RESET', 'ADMIN', 'MEMBERSHIP_REMOVED',
     'SESSION_REVOKED', 'PASSWORD_CHANGED', 'ACCOUNT_DELETED'));
ALTER TABLE user_sessions DROP CHECK ck_user_sessions_reason;
ALTER TABLE user_sessions ADD CONSTRAINT ck_user_sessions_reason CHECK (revoke_reason IS NULL OR revoke_reason IN
    ('ROTATED', 'LOGOUT', 'REUSE_DETECTED', 'PASSWORD_RESET', 'ADMIN', 'MEMBERSHIP_REMOVED',
     'SESSION_REVOKED', 'PASSWORD_CHANGED', 'ACCOUNT_DELETED'));
