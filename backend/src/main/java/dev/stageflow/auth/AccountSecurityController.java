package dev.stageflow.auth;

import java.util.List;

import dev.stageflow.auth.AuthDtos.ChangePasswordRequest;
import dev.stageflow.auth.AuthDtos.SessionResponse;
import dev.stageflow.security.AuthCookies;
import dev.stageflow.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Account security for ANY authenticated role (students, recruiters, admins): active sessions and password change.
 * Every operation is scoped to the caller's own user id taken from the validated token, never from the URL.
 */
@Tag(name = "Account security")
@RestController
@RequestMapping("/api/v1/account")
public class AccountSecurityController {

    private final SessionService sessions;
    private final AuthService authService;
    private final AuthCookies cookies;

    public AccountSecurityController(SessionService sessions, AuthService authService, AuthCookies cookies) {
        this.sessions = sessions;
        this.authService = authService;
        this.cookies = cookies;
    }

    @Operation(summary = "Active sessions of the caller (coarse device label, dates, which one is current)")
    @GetMapping("/sessions")
    public List<SessionResponse> list(@AuthenticationPrincipal AuthUser user) {
        return sessions.list(user.id(), user.sessionId());
    }

    @Operation(summary = "Ends one of the caller's sessions (404 for an unknown or foreign id)")
    @DeleteMapping("/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@AuthenticationPrincipal AuthUser user, @PathVariable String id, HttpServletResponse res) {
        sessions.revokeOwned(user.id(), id);
        if (id.equals(user.sessionId())) cookies.clear(res); // revoking the current device = logging out
    }

    @Operation(summary = "Ends every session except the current one")
    @PostMapping("/sessions/revoke-others")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeOthers(@AuthenticationPrincipal AuthUser user) {
        if (user.sessionId() == null) {
            sessions.revokeAll(user.id(), RevokeReason.SESSION_REVOKED); // legacy token: cannot tell which one to keep
        } else {
            sessions.revokeOthers(user.id(), user.sessionId(), RevokeReason.SESSION_REVOKED);
        }
    }

    @Operation(summary = "Logs the caller out of every device, this one included")
    @PostMapping("/sessions/revoke-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeAll(@AuthenticationPrincipal AuthUser user, HttpServletResponse res) {
        sessions.revokeAll(user.id(), RevokeReason.SESSION_REVOKED);
        cookies.clear(res);
    }

    @Operation(summary = "Changes the password (current password required); other sessions are ended")
    @PostMapping("/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody ChangePasswordRequest req,
                               HttpServletRequest httpReq) {
        authService.changePassword(user.id(), user.sessionId(), req.currentPassword(), req.newPassword(), httpReq.getRemoteAddr());
    }
}
