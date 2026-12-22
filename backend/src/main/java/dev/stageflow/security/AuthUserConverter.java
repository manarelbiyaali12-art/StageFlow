package dev.stageflow.security;

import dev.stageflow.auth.SessionService;
import dev.stageflow.user.User;
import dev.stageflow.user.UserRepository;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Turns a validated JWT into our principal. Two server-side checks make JWTs revocable:
 * <ol>
 *   <li>the user is reloaded, so a suspended/deleted account or a role change applies immediately;</li>
 *   <li>the "sid" claim must point to a live session, so logout, "revoke this device", password change/reset
 *       and reuse detection end the access token too, not only the refresh token.</li>
 * </ol>
 * Cost: two primary-key lookups per authenticated request (JWT is no longer purely stateless; see ADR-028).
 */
@Component
public class AuthUserConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    static final String SESSION_CLAIM = "sid";

    private final UserRepository users;
    private final SessionService sessions;

    private final MfaPolicy mfa;

    public AuthUserConverter(UserRepository users, SessionService sessions, MfaPolicy mfa) {
        this.users = users;
        this.sessions = sessions;
        this.mfa = mfa;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        User user = users.findById(Long.valueOf(jwt.getSubject()))
                .orElseThrow(() -> new DisabledException("Account not found"));
        if (!user.isActive()) {
            throw new DisabledException("Account suspended");
        }
        String sid = jwt.getClaimAsString(SESSION_CLAIM);
        // Fail closed: every supported access token must belong to a live server-side session.
        if (sid == null || sid.isBlank() || !sessions.isActive(sid, user.getId())) {
            throw new DisabledException("Session revoked");
        }
        if ((mfa.required(user) && mfa.version(user) == null) || !sessions.permitsMfa(sid, user.getId(), mfa.version(user))) {
            throw new DisabledException("MFA session required");
        }
        return new AuthUserAuthentication(new AuthUser(user.getId(), user.getEmail(), user.getFullName(), user.getRole(), sid), jwt);
    }
}
