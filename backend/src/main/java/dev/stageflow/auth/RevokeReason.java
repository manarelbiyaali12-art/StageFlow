package dev.stageflow.auth;

/**
 * Why a session / refresh token stopped being valid (kept for forensics and for the concurrency grace rule).
 * Keep in sync with the CHECK constraints of V3, V7 and V8.
 */
public enum RevokeReason {
    ROTATED, LOGOUT, REUSE_DETECTED, PASSWORD_RESET, ADMIN, MEMBERSHIP_REMOVED, SESSION_REVOKED, PASSWORD_CHANGED, ACCOUNT_DELETED
}
