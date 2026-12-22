package dev.stageflow.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Brute-force protection stored in MySQL (v1.1). The v1.0 in-memory map was lost on restart and
 * not shared between instances; a table with an atomic upsert fixes both without adding Redis.
 *
 * <ul>
 *   <li>email + IP : 5 failures / 15 min (stops one attacker on one account)</li>
 *   <li>email alone: 20 failures / 15 min (stops credential stuffing spread over many IPs)</li>
 * </ul>
 * Keys are SHA-256 hashes: the table never contains e-mail addresses or IPs.
 */
@Service
public class LoginAttemptService {

    static final int MAX_PER_EMAIL_AND_IP = 5;
    static final int MAX_PER_EMAIL = 20;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private final LoginThrottleRepository repository;
    private final Clock clock;

    public LoginAttemptService(LoginThrottleRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public boolean isBlocked(String email, String ip) {
        Instant windowStart = clock.instant().minus(WINDOW);
        return repository.failuresSince(key(email, ip), windowStart) >= MAX_PER_EMAIL_AND_IP
                || repository.failuresSince(key(email, null), windowStart) >= MAX_PER_EMAIL;
    }

    /** REQUIRES_NEW: the failure must be committed even though the login transaction fails. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(String email, String ip) {
        Instant now = clock.instant();
        repository.recordFailure(key(email, ip), now, now.minus(WINDOW));
        repository.recordFailure(key(email, null), now, now.minus(WINDOW));
    }

    @Transactional
    public void reset(String email, String ip) {
        repository.deleteById(key(email, ip));
        repository.deleteById(key(email, null));
    }

    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT1H")
    @Transactional
    public void purge() {
        repository.purgeOlderThan(clock.instant().minus(WINDOW.multipliedBy(2)));
    }

    static String key(String email, String ip) {
        String raw = email.trim().toLowerCase(Locale.ROOT) + (ip == null ? "" : "|" + ip);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
