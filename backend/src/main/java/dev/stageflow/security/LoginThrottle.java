package dev.stageflow.security;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "login_throttle")
public class LoginThrottle {

    @Id
    @Column(name = "throttle_key", length = 64)
    private String key;

    @Column(nullable = false)
    private int failures;

    @Column(name = "window_started_at", nullable = false)
    private Instant windowStartedAt;

    protected LoginThrottle() { }

    public String getKey() { return key; }
    public int getFailures() { return failures; }
    public Instant getWindowStartedAt() { return windowStartedAt; }
}
