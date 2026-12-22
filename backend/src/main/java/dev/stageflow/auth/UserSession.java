package dev.stageflow.auth;

import java.time.Instant;

import jakarta.persistence.*;

/**
 * One login on one device. {@code id} is the refresh-token family id and the "sid" claim of the access token.
 * Only a coarse device label is stored: no raw User-Agent, no IP address (data minimisation).
 */
@Entity
@Table(name = "user_sessions")
public class UserSession {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "device_label", nullable = false, length = 120)
    private String deviceLabel;

    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "last_active_at", nullable = false) private Instant lastActiveAt;
    @Column(name = "revoked_at") private Instant revokedAt;
    @Enumerated(EnumType.STRING) @Column(name = "revoke_reason", length = 20) private RevokeReason revokeReason;

    @Column(name = "mfa_version", length = 64) private String mfaVersion;

    protected UserSession() { }

    public UserSession(String id, Long userId, String deviceLabel, Instant now) {
        this.id = id;
        this.userId = userId;
        this.deviceLabel = deviceLabel;
        this.createdAt = now;
        this.lastActiveAt = now;
    }

    public String getMfaVersion() { return mfaVersion; }
    public void setMfaVersion(String version) { this.mfaVersion = version; }

    public void touch(Instant now) { if (revokedAt == null) lastActiveAt = now; }

    public void revoke(Instant now, RevokeReason reason) {
        if (revokedAt == null) {
            revokedAt = now;
            revokeReason = reason;
        }
    }

    public boolean isRevoked() { return revokedAt != null; }

    public String getId() { return id; }
    public Long getUserId() { return userId; }
    public String getDeviceLabel() { return deviceLabel; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastActiveAt() { return lastActiveAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public RevokeReason getRevokeReason() { return revokeReason; }
}
