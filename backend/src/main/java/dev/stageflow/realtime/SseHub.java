package dev.stageflow.realtime;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Keeps the open Server-Sent-Events connections of each user (one per browser tab).
 * Events are always addressed to a user id, so a user can never receive another user's events.
 *
 * <p>Limitation (documented in DECISIONS.md, ADR-016): connections live in this JVM. With several
 * backend instances, events must be fanned out through a broker (e.g. Redis pub/sub or MySQL polling);
 * the persistent notifications in MySQL stay the source of truth either way.</p>
 */
@Component
public class SseHub {

    private static final Logger log = LoggerFactory.getLogger(SseHub.class);
    static final int MAX_CONNECTIONS_PER_USER = 5;
    static final long TIMEOUT_MS = 30 * 60 * 1000L; // the browser reconnects automatically

    /** One open stream and the session (login) it was opened under, so ending a session can close its streams. */
    private record Conn(Long userId, String sessionId, SseEmitter emitter) { }

    private final Map<Long, List<Conn>> emitters = new ConcurrentHashMap<>();

    /** @param sessionId the "sid" of the authenticated session (null only for pre-1.2.0 tokens, which cannot be targeted) */
    public SseEmitter connect(Long userId, String sessionId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        List<Conn> list = emitters.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>());
        while (list.size() >= MAX_CONNECTIONS_PER_USER) {
            Conn oldest = list.removeFirst();
            oldest.emitter().complete();
        }
        list.add(new Conn(userId, sessionId, emitter));
        Runnable cleanup = () -> remove(userId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());
        send(emitter, userId, "ready", Map.of("connected", true));
        return emitter;
    }

    public void sendToUser(Long userId, String event, Object data) {
        List<Conn> list = emitters.get(userId);
        if (list == null) return;
        for (Conn c : list) send(c.emitter(), userId, event, data);
    }

    public int connectionCount(Long userId) {
        return emitters.getOrDefault(userId, List.of()).size();
    }

    /** Comment line every 25 s: keeps proxies from closing idle connections and detects dead clients. */
    @Scheduled(fixedRate = 25_000)
    public void heartbeat() {
        emitters.forEach((userId, list) -> list.forEach(c -> {
            try {
                c.emitter().send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException ex) {
                remove(userId, c.emitter());
            }
        }));
    }

    private void send(SseEmitter emitter, Long userId, String event, Object data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data));
        } catch (IOException | IllegalStateException ex) {
            log.debug("Dropping dead SSE connection of user {}", userId);
            remove(userId, emitter);
        }
    }

    /**
     * Closes the streams of one session (logout, "revoke this device", reuse detection). The browser's retry then gets a 401.
     * Victims are collected and detached first and completed afterwards: complete() fires the completion callback, which
     * edits the same list, so completing while iterating/removing in place would throw ConcurrentModificationException.
     */
    public int closeSession(String sessionId) {
        List<Conn> victims = new ArrayList<>();
        emitters.values().forEach(list -> list.forEach(c -> { if (sessionId.equals(c.sessionId())) victims.add(c); }));
        return closeAll(victims);
    }

    /** Closes every stream of a user, except those of {@code keepSessionId} when given (password change, "sign out others"). */
    public int closeUser(Long userId, String keepSessionId) {
        List<Conn> list = emitters.get(userId);
        if (list == null) return 0;
        List<Conn> victims = new ArrayList<>();
        for (Conn c : list) {
            if (keepSessionId == null || !keepSessionId.equals(c.sessionId())) victims.add(c);
        }
        return closeAll(victims);
    }

    private int closeAll(List<Conn> victims) {
        for (Conn c : victims) {
            remove(c.userId(), c.emitter());
            c.emitter().complete();
        }
        return victims.size();
    }

    private void remove(Long userId, SseEmitter emitter) {
        List<Conn> list = emitters.get(userId);
        if (list != null) {
            list.removeIf(c -> c.emitter() == emitter);
            if (list.isEmpty()) emitters.remove(userId, list);
        }
    }
}
