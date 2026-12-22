package dev.stageflow.realtime;

import dev.stageflow.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "Realtime")
@RestController
public class StreamController {

    private final SseHub hub;

    public StreamController(SseHub hub) {
        this.hub = hub;
    }

    /**
     * Server-Sent Events stream for the logged-in user. Authenticated by the same HttpOnly cookie as every
     * other call (EventSource sends same-origin cookies): no token in the URL, no extra handshake.
     * Events: ready, notification, unread-count, message.
     */
    @Operation(summary = "Realtime event stream (text/event-stream)")
    @GetMapping(path = "/api/v1/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal AuthUser user, HttpServletResponse response) {
        response.setHeader("X-Accel-Buffering", "no"); // tells Nginx not to buffer the stream
        response.setHeader("Cache-Control", "no-cache");
        return hub.connect(user.id(), user.sessionId());
    }
}
