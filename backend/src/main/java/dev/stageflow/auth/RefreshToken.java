package dev.stageflow.auth;

import java.time.Instant;

import dev.stageflow.user.User;
import jakarta.persistence.*;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "family_id", nullable = false, length = 36)
    private String familyId;

    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "revoked_at") private Instant revokedAt;
    @Enumerated(EnumType.STRING) @Column(name = "revoke_reason", length = 20) private RevokeReason revokeReason;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected RefreshToken() { }

    public RefreshToken(User user, String tokenHash, String familyId, Instant expiresAt) {
        this.user = user;
        this.tokenHash = tokenHash;
        this.familyId = familyId;
        this.expiresAt = expiresAt;
        this.createdAt = Instant.now();
    }

    public boolean isUsable(Instant now) { return revokedAt == null && expiresAt.isAfter(now); }
    public boolean isExpired(Instant now) { return !expiresAt.isAfter(now); }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getFamilyId() { return familyId; }
    public Instant getRevokedAt() { return revokedAt; }
    public RevokeReason getRevokeReason() { return revokeReason; }
}
