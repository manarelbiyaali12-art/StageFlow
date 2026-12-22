package dev.stageflow.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LoginAttemptServiceTest {

    private final LoginThrottleRepository repo = mock(LoginThrottleRepository.class);
    private final Instant now = Instant.parse("2026-11-27T10:00:00Z");
    private final LoginAttemptService service = new LoginAttemptService(repo, Clock.fixed(now, ZoneOffset.UTC));

    @Test
    void keysAreHashedAndCaseInsensitiveSoNoRawEmailOrIpIsStored() {
        String k = LoginAttemptService.key(" Amina@Demo.dev ", "10.0.0.1");
        assertThat(k).hasSize(64).matches("[0-9a-f]+").doesNotContain("amina");
        assertThat(k).isEqualTo(LoginAttemptService.key("amina@demo.dev", "10.0.0.1"));
        assertThat(k).isNotEqualTo(LoginAttemptService.key("amina@demo.dev", null));
    }

    @Test
    void blocksAfterFiveFailuresFromTheSameIp() {
        when(repo.failuresSince(eq(LoginAttemptService.key("a@b.c", "1.1.1.1")), any())).thenReturn(5);
        assertThat(service.isBlocked("a@b.c", "1.1.1.1")).isTrue();
        assertThat(service.isBlocked("a@b.c", "2.2.2.2")).isFalse();
    }

    @Test
    void blocksAnAccountAttackedFromManyIps() {
        when(repo.failuresSince(eq(LoginAttemptService.key("a@b.c", null)), any())).thenReturn(20);
        assertThat(service.isBlocked("a@b.c", "9.9.9.9")).isTrue();
    }

    @Test
    void onlyCountsFailuresInsideTheFifteenMinuteWindow() {
        service.isBlocked("a@b.c", "1.1.1.1");
        verify(repo).failuresSince(LoginAttemptService.key("a@b.c", "1.1.1.1"), now.minusSeconds(15 * 60));
    }

    @Test
    void recordsBothCountersOnFailure() {
        service.recordFailure("a@b.c", "1.1.1.1");
        verify(repo).recordFailure(LoginAttemptService.key("a@b.c", "1.1.1.1"), now, now.minusSeconds(900));
        verify(repo).recordFailure(LoginAttemptService.key("a@b.c", null), now, now.minusSeconds(900));
    }
}
