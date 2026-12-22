package dev.stageflow.security;

import java.util.Optional;
import dev.stageflow.auth.SessionService;
import dev.stageflow.user.User;
import dev.stageflow.user.UserRepository;
import dev.stageflow.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.oauth2.jwt.Jwt;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthUserConverterTest {
    private final UserRepository users = mock(UserRepository.class);
    private final SessionService sessions = mock(SessionService.class);
    private final MfaPolicy mfa = mock(MfaPolicy.class);
    private final AuthUserConverter converter = new AuthUserConverter(users, sessions, mfa);
    private Jwt token(String sid) {
        var b = Jwt.withTokenValue("unit-test").header("alg", "HS256").subject("7");
        if (sid != null) b.claim("sid", sid);
        return b.build();
    }
    private void activeUser() {
        User user = mock(User.class);
        when(user.isActive()).thenReturn(true); when(user.getId()).thenReturn(7L);
        when(user.getEmail()).thenReturn("student@example.test"); when(user.getFullName()).thenReturn("Student");
        when(user.getRole()).thenReturn(Role.STUDENT);
        when(users.findById(7L)).thenReturn(Optional.of(user));
    }
    @Test void missingBlankAndRevokedSessionDenied() {
        activeUser();
        for (String sid : new String[]{null, "", "revoked"})
            assertThatThrownBy(() -> converter.convert(token(sid))).isInstanceOf(DisabledException.class);
    }
    @Test void privilegedSessionWithoutMfaDenied() {
        activeUser(); when(sessions.isActive("valid", 7L)).thenReturn(true);
        when(mfa.required(any(User.class))).thenReturn(true);
        when(mfa.version(any(User.class))).thenReturn("version");
        assertThatThrownBy(() -> converter.convert(token("valid"))).isInstanceOf(DisabledException.class);
        when(sessions.permitsMfa("valid", 7L, "version")).thenReturn(true);
        assertThat(converter.convert(token("valid")).isAuthenticated()).isTrue();
    }
    @Test void liveSessionAccepted() {
        activeUser(); when(sessions.isActive("valid", 7L)).thenReturn(true);
        when(sessions.permitsMfa("valid", 7L, null)).thenReturn(true);
        assertThat(converter.convert(token("valid")).isAuthenticated()).isTrue();
    }
}
