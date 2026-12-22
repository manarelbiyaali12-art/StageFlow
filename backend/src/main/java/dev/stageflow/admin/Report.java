package dev.stageflow.admin;

import java.time.Instant;

import dev.stageflow.internship.InternshipOffer;
import dev.stageflow.user.User;
import jakarta.persistence.*;

@Entity
@Table(name = "reports")
public class Report {

    public enum Reason { SCAM, MISLEADING, DISCRIMINATORY, INAPPROPRIATE, OTHER }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id")
    private User reporter;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offer_id")
    private InternshipOffer offer;

    @Enumerated(EnumType.STRING) @Column(nullable = false) private Reason reason;
    @Column(length = 1000) private String details;
    @Column(nullable = false, length = 20) private String status = "OPEN";
    @Column(length = 500) private String resolution;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by_id")
    private User resolvedBy;

    @Column(name = "resolved_at") private Instant resolvedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected Report() { }

    public Report(User reporter, InternshipOffer offer, Reason reason, String details) {
        this.reporter = reporter;
        this.offer = offer;
        this.reason = reason;
        this.details = details;
        this.createdAt = Instant.now();
    }

    public void resolve(User admin, String status, String resolution) {
        this.status = status;
        this.resolution = resolution;
        this.resolvedBy = admin;
        this.resolvedAt = Instant.now();
    }

    public Long getId() { return id; }
    public User getReporter() { return reporter; }
    public InternshipOffer getOffer() { return offer; }
    public Reason getReason() { return reason; }
    public String getDetails() { return details; }
    public String getStatus() { return status; }
    public String getResolution() { return resolution; }
    public Instant getResolvedAt() { return resolvedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
