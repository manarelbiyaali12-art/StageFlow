package dev.stageflow.auth;

/**
 * Published when sessions end, delivered AFTER the transaction commits so realtime connections are closed only once the
 * revocation is durable. Exactly one of the scopes applies: one session, all of a user's sessions, or all but one.
 *
 * @param userId          owner, or null when only a session id is known (logout by token)
 * @param sessionId       the single session that ended, or null
 * @param keepSessionId   with sessionId == null: the one session of the user that stays open, or null to close them all
 */
public record SessionsRevokedEvent(Long userId, String sessionId, String keepSessionId) {

    public static SessionsRevokedEvent one(String sessionId) { return new SessionsRevokedEvent(null, sessionId, null); }
    public static SessionsRevokedEvent all(Long userId) { return new SessionsRevokedEvent(userId, null, null); }
    public static SessionsRevokedEvent allExcept(Long userId, String keep) { return new SessionsRevokedEvent(userId, null, keep); }
}
