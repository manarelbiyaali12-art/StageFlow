package dev.stageflow.messaging;

import java.time.Instant;

import dev.stageflow.application.Application;
import jakarta.persistence.*;

/** One conversation per application: participants are implied (candidate + offer's company recruiters). */
@Entity
@Table(name = "conversations")
public class Conversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", unique = true)
    private Application application;

    @Column(name = "last_message_at") private Instant lastMessageAt;
    @Column(name = "student_last_read_at") private Instant studentLastReadAt;
    @Column(name = "company_last_read_at") private Instant companyLastReadAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected Conversation() { }

    public Conversation(Application application) {
        this.application = application;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Application getApplication() { return application; }
    public Instant getLastMessageAt() { return lastMessageAt; }
    public void setLastMessageAt(Instant lastMessageAt) { this.lastMessageAt = lastMessageAt; }
    public Instant getStudentLastReadAt() { return studentLastReadAt; }
    public void setStudentLastReadAt(Instant t) { this.studentLastReadAt = t; }
    public Instant getCompanyLastReadAt() { return companyLastReadAt; }
    public void setCompanyLastReadAt(Instant t) { this.companyLastReadAt = t; }
}
