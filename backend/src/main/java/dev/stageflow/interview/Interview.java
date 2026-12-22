package dev.stageflow.interview;

import java.time.Instant;

import dev.stageflow.application.Application;
import dev.stageflow.shared.exception.BusinessRuleException;
import dev.stageflow.user.User;
import jakarta.persistence.*;

@Entity
@Table(name = "interviews")
public class Interview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id")
    private Application application;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id")
    private User createdBy;

    @Column(name = "scheduled_at", nullable = false) private Instant scheduledAt;
    @Column(name = "duration_minutes", nullable = false) private int durationMinutes;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private InterviewMode mode;
    private String location;
    @Column(name = "meeting_url", length = 500) private String meetingUrl;
    @Column(columnDefinition = "TEXT") private String instructions;
    @Column(name = "internal_notes", columnDefinition = "TEXT") private String internalNotes;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private InterviewStatus status = InterviewStatus.PROPOSED;
    @Column(name = "student_message", length = 500) private String studentMessage;
    @Column(name = "reminder_sent_at") private Instant reminderSentAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected Interview() { }

    public Interview(Application application, User createdBy) {
        this.application = application;
        this.createdBy = createdBy;
        this.createdAt = this.updatedAt = Instant.now();
    }

    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public void requireActive() {
        if (!status.isActive()) throw new BusinessRuleException("interview-closed", "This interview is " + status.name().toLowerCase() + ".");
    }

    public Long getId() { return id; }
    public Application getApplication() { return application; }
    public User getCreatedBy() { return createdBy; }
    public Instant getScheduledAt() { return scheduledAt; }
    public void setScheduledAt(Instant scheduledAt) { this.scheduledAt = scheduledAt; }
    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes; }
    public InterviewMode getMode() { return mode; }
    public void setMode(InterviewMode mode) { this.mode = mode; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getMeetingUrl() { return meetingUrl; }
    public void setMeetingUrl(String meetingUrl) { this.meetingUrl = meetingUrl; }
    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }
    public String getInternalNotes() { return internalNotes; }
    public void setInternalNotes(String internalNotes) { this.internalNotes = internalNotes; }
    public InterviewStatus getStatus() { return status; }
    public void setStatus(InterviewStatus status) { this.status = status; }
    public String getStudentMessage() { return studentMessage; }
    public void setStudentMessage(String studentMessage) { this.studentMessage = studentMessage; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReminderSentAt() { return reminderSentAt; }
    public void markReminded(Instant at) { this.reminderSentAt = at; }
}
