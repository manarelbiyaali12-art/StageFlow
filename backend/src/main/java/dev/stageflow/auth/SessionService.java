package dev.stageflow.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import dev.stageflow.admin.AuditService;
import dev.stageflow.auth.AuthDtos.SessionResponse;
import dev.stageflow.security.SecurityProperties;
import dev.stageflow.shared.exception.NotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Server-side session registry. A session is one refresh-token family; its id is also the "sid" claim of the
 * access token. Revoking a session therefore kills the refresh token (no new access token) AND the access token
 * still in circulation (the JWT converter checks the session on every request).
 */
@Service
public class SessionService {

    private final UserSessionRepository sessions;
    private final RefreshTokenRepository refreshTokens;
    private final AuditService audit;
    private final SecurityProperties props;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public SessionService(UserSessionRepository sessions, RefreshTokenRepository refreshTokens, AuditService audit,
                          SecurityProperties props, Clock clock, ApplicationEventPublisher events) {
        this.sessions = sessions;
        this.refreshTokens = refreshTokens;
        this.audit = audit;
        this.props = props;
        this.clock = clock;
        this.events = events;
    }

    /** Opens a session for a fresh login. Returns its id (= refresh family id = "sid"). */
    @Transactional
    public String open(Long userId, String userAgent) {
        return open(userId, userAgent, null);
    }

    @Transactional
    public String open(Long userId, String userAgent, String mfaVersion) {
        String id = UUID.randomUUID().toString();
        UserSession session = new UserSession(id, userId, DeviceLabel.from(userAgent), clock.instant());
        session.setMfaVersion(mfaVersion);
        sessions.save(session);
        return id;
    }

    /** Fail-closed: a missing or revoked session is not active. One primary-key lookup, no entity loaded. */
    @Transactional(readOnly = true)
    public boolean isActive(String sessionId, Long userId) {
        return sessionId != null && userId != null && sessions.existsByIdAndUserIdAndRevokedAtIsNull(sessionId, userId);
    }

    @Transactional(readOnly = true)
    public boolean permitsMfa(String id, Long userId, String version) {
        return sessions.findByIdAndUserId(id, userId).filter(s -> !s.isRevoked() && java.util.Objects.equals(s.getMfaVersion(), version)).isPresent();
    }

    /** Locks the session row — the FIRST lock of the lock order (see {@link UserSessionRepository#findByIdForUpdate}). */
    @Transactional
    public Optional<UserSession> lockSession(String sessionId) {
        return sessions.findByIdForUpdate(sessionId);
    }

    /** Usable = not revoked, owned by the user, and refreshed within the refresh-token lifetime (an idle session is dead). */
    public boolean isLive(UserSession s, Long userId) {
        Instant liveAfter = clock.instant().minus(props.refreshTokenTtl());
        return s.getUserId().equals(userId) && !s.isRevoked() && s.getLastActiveAt().isAfter(liveAfter);
    }

    /** Last-activity bookkeeping happens on refresh (at most every access-token lifetime), not on every request. */
    @Transactional
    public void touch(String sessionId) {
        sessions.touch(sessionId, clock.instant());
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> list(Long userId, String currentSessionId) {
        return sessions.findByUserIdAndRevokedAtIsNullAndLastActiveAtAfterOrderByLastActiveAtDesc(userId, clock.instant().minus(props.refreshTokenTtl())).stream()
                .map(s -> new SessionResponse(s.getId(), s.getDeviceLabel(), s.getCreatedAt(), s.getLastActiveAt(),
                        s.getId().equals(currentSessionId)))
                .toList();
    }

    /** Ends one of the caller's own sessions. Someone else's id looks exactly like an unknown id (404). */
    @Transactional
    public void revokeOwned(Long userId, String sessionId) {
        UserSession s = sessions.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new NotFoundException("session-not-found", "Session not found."));
        revokeSession(s.getId(), RevokeReason.SESSION_REVOKED);
        audit.log(userId, "SESSION_REVOKED", "USER", userId, "session " + sessionId);
    }

    /** Ends every session except the current one (the user stays logged in on this device). */
    @Transactional
    public void revokeOthers(Long userId, String currentSessionId, RevokeReason reason) {
        Instant now = clock.instant();
        sessions.revokeAllExcept(userId, currentSessionId, now, reason);
        refreshTokens.revokeAllExceptFamily(userId, currentSessionId, now, reason);
        audit.log(userId, "SESSIONS_REVOKED_OTHERS", "USER", userId, reason.name());
        events.publishEvent(SessionsRevokedEvent.allExcept(userId, currentSessionId));
    }

    /** Ends every session of the user (password reset, suspension, removal, "log out everywhere"). */
    @Transactional
    public void revokeAll(Long userId, RevokeReason reason) {
        Instant now = clock.instant();
        sessions.revokeAllForUser(userId, now, reason);
        refreshTokens.revokeAllForUser(userId, now, reason);
        events.publishEvent(SessionsRevokedEvent.all(userId));
    }

    /** Ends one session by id, whoever owns it (logout, reuse detection). Idempotent. */
    @Transactional
    public void revokeSession(String sessionId, RevokeReason reason) {
        Instant now = clock.instant();
        sessions.revokeOne(sessionId, now, reason);
        refreshTokens.revokeFamily(sessionId, now, reason);
        events.publishEvent(SessionsRevokedEvent.one(sessionId));
    }

    /** Housekeeping: revoked sessions are kept 30 days for forensics; sessions idle longer than a refresh token lives are dead. */
    @Transactional
    public int purge() {
        Instant now = clock.instant();
        Duration idle = props.refreshTokenTtl().plus(Duration.ofDays(1));
        return sessions.purge(now.minus(Duration.ofDays(30)), now.minus(idle));
    }
}
