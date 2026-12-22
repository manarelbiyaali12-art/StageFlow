package dev.stageflow.admin;

import java.time.Instant;

import jakarta.persistence.*;

/** Append-only log of security-relevant and administrative actions. */
@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "actor_id") private Long actorId;
    @Column(nullable = false, length = 60) private String action;
    @Column(name = "target_type", length = 40) private String targetType;
    @Column(name = "target_id") private Long targetId;
    @Column(length = 1000) private String details;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected AuditLog() { }

    public AuditLog(Long actorId, String action, String targetType, Long targetId, String details) {
        this.actorId = actorId;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.details = details == null ? null : details.substring(0, Math.min(details.length(), 1000));
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getActorId() { return actorId; }
    public String getAction() { return action; }
    public String getTargetType() { return targetType; }
    public Long getTargetId() { return targetId; }
    public String getDetails() { return details; }
    public Instant getCreatedAt() { return createdAt; }
}
