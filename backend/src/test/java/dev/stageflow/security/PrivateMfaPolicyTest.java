package dev.stageflow.security;

import dev.stageflow.user.Role;
import dev.stageflow.user.User;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class PrivateMfaPolicyTest {
    @TempDir Path dir;
    private final Clock clock = Clock.fixed(Instant.ofEpochSecond(1234567890), ZoneOffset.UTC);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private User user(Role role) {
        User u = mock(User.class);
        when(u.getEmail()).thenReturn("admin@example.test"); when(u.getRole()).thenReturn(role); when(u.getId()).thenReturn(7L);
        return u;
    }
    @Test void adminWithoutEnrollmentCannotUseSession() {
        var policy = new MfaPolicy("", true, jdbc, clock);
        var admin = user(Role.ADMIN);
        assertThat(policy.required(admin)).isTrue();
        assertThat(policy.permits(admin, null)).isFalse();
        assertThat(policy.verify(admin, "123456")).isFalse();
        assertThat(policy.required(user(Role.STUDENT))).isFalse();
    }
    @Test void validCodeCannotBeReplayedAndOldSessionRejected() throws Exception {
        // Public RFC test key, never a real credential.
        String key = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";
        Path file = Files.writeString(dir.resolve("mfa-test"), "admin@example.test " + key + "\n");
        var policy = new MfaPolicy(file.toString(), true, jdbc, clock);
        var admin = user(Role.ADMIN);
        long step = clock.instant().getEpochSecond() / 30;
        String otp = Totp.code(Totp.decode(key), step, 6);
        when(jdbc.update("update users set mfa_last_step = ? where id = ? and mfa_last_step < ?", step, 7L, step)).thenReturn(1, 0);
        assertThat(policy.verify(admin, otp)).isTrue();
        assertThat(policy.verify(admin, otp)).isFalse();
        assertThat(policy.permits(admin, "obsolete")).isFalse();
        assertThat(policy.permits(admin, policy.version(admin))).isTrue();
    }
}
