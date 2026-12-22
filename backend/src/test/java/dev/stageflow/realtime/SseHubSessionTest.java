package dev.stageflow.realtime;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Realtime streams must die with their session (v1.2.0). Pure unit test: no Spring context. */
class SseHubSessionTest {

    @Test
    void closeSessionClosesOnlyThatSessionsStreams() {
        SseHub hub = new SseHub();
        hub.connect(1L, "sid-a");
        hub.connect(1L, "sid-a");
        hub.connect(1L, "sid-b");
        assertThat(hub.closeSession("sid-a")).isEqualTo(2);
        assertThat(hub.connectionCount(1L)).isEqualTo(1);
    }

    @Test
    void closeUserKeepsTheCurrentSessionWhenAsked() {
        SseHub hub = new SseHub();
        hub.connect(1L, "sid-a");
        hub.connect(1L, "sid-b");
        hub.connect(2L, "sid-c"); // another user: never touched
        assertThat(hub.closeUser(1L, "sid-a")).isEqualTo(1);
        assertThat(hub.connectionCount(1L)).isEqualTo(1);
        assertThat(hub.connectionCount(2L)).isEqualTo(1);
        assertThat(hub.closeUser(1L, null)).isEqualTo(1);
        assertThat(hub.connectionCount(1L)).isZero();
    }

    @Test
    void closingAnUnknownSessionIsHarmless() {
        SseHub hub = new SseHub();
        assertThat(hub.closeSession("nope")).isZero();
        assertThat(hub.closeUser(99L, null)).isZero();
    }
}
