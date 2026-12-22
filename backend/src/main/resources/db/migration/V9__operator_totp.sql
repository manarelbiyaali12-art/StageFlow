-- Non-destructive. Historic sessions are not MFA-authenticated.
ALTER TABLE users ADD COLUMN mfa_last_step BIGINT NOT NULL DEFAULT -1;
ALTER TABLE user_sessions ADD COLUMN mfa_version VARCHAR(64) NULL;
