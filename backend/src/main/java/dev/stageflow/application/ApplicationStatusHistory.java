package dev.stageflow.application;

import java.time.Instant;

import dev.stageflow.user.User;
import jakarta.persistence.*;

@Entity
@Table(name = "application_status_history")
public class ApplicationStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id")
    private Application application;

    @Enumerated(EnumType.STRING) @Column(name = "from_status") private ApplicationStatus fromStatus;
    @Enumerated(EnumType.STRING) @Column(name = "to_status", nullable = false) private ApplicationStatus toStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by_id")
    private User changedBy;

    @Column(length = 500) private String note;
    @Column(name = "changed_at", nullable = false) private Instant changedAt;

    protected ApplicationStatusHistory() { }

    public ApplicationStatusHistory(Application application, ApplicationStatus from, ApplicationStatus to, User changedBy, String note) {
        this(application, from, to, changedBy, note, Instant.now());
    }

    public ApplicationStatusHistory(Application application, ApplicationStatus from, ApplicationStatus to, User changedBy,
                                    String note, Instant changedAt) {
        this.application = application;
        this.fromStatus = from;
        this.toStatus = to;
        this.changedBy = changedBy;
        this.note = note;
        this.changedAt = changedAt;
    }

    public Long getId() { return id; }
    public Application getApplication() { return application; }
    public ApplicationStatus getFromStatus() { return fromStatus; }
    public ApplicationStatus getToStatus() { return toStatus; }
    public User getChangedBy() { return changedBy; }
    public String getNote() { return note; }
    public Instant getChangedAt() { return changedAt; }
}
