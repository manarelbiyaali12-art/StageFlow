package dev.stageflow.auth;

import java.time.Duration;

public enum TokenPurpose {
    EMAIL_VERIFICATION(Duration.ofHours(24)),
    PASSWORD_RESET(Duration.ofMinutes(30));

    private final Duration ttl;

    TokenPurpose(Duration ttl) { this.ttl = ttl; }

    public Duration ttl() { return ttl; }
}
