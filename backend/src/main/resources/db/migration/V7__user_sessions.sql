-- =====================================================================
-- V7 — Server-side sessions (StageFlow 1.2.0)
-- A session = one login on one device = one refresh-token family.
-- Its id is the refresh family_id AND the "sid" claim of the access token,
-- so revoking the row invalidates BOTH tokens at once.
-- Additive only. V1..V6 are untouched.
-- Privacy: only a coarse device label ("Chrome on Windows") is stored,
-- never the raw User-Agent and never the IP address.
-- =====================================================================

CREATE TABLE user_sessions (
    id             CHAR(36)     NOT NULL,
    user_id        BIGINT       NOT NULL,
    device_label   VARCHAR(120) NOT NULL,
    created_at     DATETIME(6)  NOT NULL,
    last_active_at DATETIME(6)  NOT NULL,
    revoked_at     DATETIME(6)  NULL,
    revoke_reason  VARCHAR(20)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_user_sessions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_user_sessions_reason CHECK (revoke_reason IS NULL OR revoke_reason IN
        ('ROTATED', 'LOGOUT', 'REUSE_DETECTED', 'PASSWORD_RESET', 'ADMIN', 'MEMBERSHIP_REMOVED',
         'SESSION_REVOKED', 'PASSWORD_CHANGED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX ix_user_sessions_user ON user_sessions (user_id, revoked_at);

-- New revocation reasons are also valid on refresh tokens.
ALTER TABLE refresh_tokens DROP CHECK ck_refresh_tokens_reason;
ALTER TABLE refresh_tokens ADD CONSTRAINT ck_refresh_tokens_reason CHECK (revoke_reason IS NULL OR revoke_reason IN
    ('ROTATED', 'LOGOUT', 'REUSE_DETECTED', 'PASSWORD_RESET', 'ADMIN', 'MEMBERSHIP_REMOVED',
     'SESSION_REVOKED', 'PASSWORD_CHANGED'));

-- Migration from 1.1.0: every refresh-token family still alive becomes a session, so nobody is logged out
-- by the upgrade. Access tokens issued before the upgrade carry no "sid" claim and simply expire (<= 15 min).
INSERT INTO user_sessions (id, user_id, device_label, created_at, last_active_at)
SELECT family_id, user_id, 'Unknown device', MIN(created_at), MAX(created_at)
FROM refresh_tokens
WHERE revoked_at IS NULL AND expires_at > UTC_TIMESTAMP(6)
GROUP BY family_id, user_id;
