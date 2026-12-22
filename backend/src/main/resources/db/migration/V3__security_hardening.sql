-- =====================================================================
-- V3 — Security hardening (StageFlow 1.1.0)
-- Additive only: existing rows stay valid and keep working.
-- =====================================================================

-- Why a refresh token was revoked: lets us tell a benign concurrent refresh
-- (ROTATED a few seconds ago) from a real replay attack (reuse long after rotation).
ALTER TABLE refresh_tokens
    ADD COLUMN revoke_reason VARCHAR(20) NULL AFTER revoked_at,
    ADD CONSTRAINT ck_refresh_tokens_reason CHECK (revoke_reason IS NULL OR revoke_reason IN
        ('ROTATED', 'LOGOUT', 'REUSE_DETECTED', 'PASSWORD_RESET', 'ADMIN', 'MEMBERSHIP_REMOVED'));

CREATE INDEX ix_refresh_tokens_user ON refresh_tokens (user_id, revoked_at);

-- Brute-force protection shared by every backend instance (replaces the in-memory map).
-- throttle_key = SHA-256 of "email|ip" or "email" — no raw e-mail or IP is stored.
CREATE TABLE login_throttle (
    throttle_key      CHAR(64)    NOT NULL,
    failures          INT         NOT NULL,
    window_started_at DATETIME(6) NOT NULL,
    PRIMARY KEY (throttle_key)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- E-mail verification. Accounts created before 1.1.0 are considered verified
-- (they were created when verification did not exist) so nobody is locked out.
ALTER TABLE users ADD COLUMN email_verified_at DATETIME(6) NULL AFTER status;
UPDATE users SET email_verified_at = created_at WHERE email_verified_at IS NULL;

-- Single-use, expiring tokens sent by e-mail. Only a SHA-256 hash is stored.
CREATE TABLE user_tokens (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    user_id     BIGINT      NOT NULL,
    purpose     VARCHAR(30) NOT NULL,
    token_hash  CHAR(64)    NOT NULL,
    expires_at  DATETIME(6) NOT NULL,
    used_at     DATETIME(6) NULL,
    created_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_user_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_user_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_user_tokens_purpose CHECK (purpose IN ('EMAIL_VERIFICATION', 'PASSWORD_RESET'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX ix_user_tokens_user_purpose ON user_tokens (user_id, purpose, created_at);
