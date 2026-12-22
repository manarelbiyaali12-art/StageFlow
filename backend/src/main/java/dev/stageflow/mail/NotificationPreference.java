package dev.stageflow.mail;

import java.time.Instant;

import jakarta.persistence.*;

@Entity
@Table(name = "notification_preferences")
public class NotificationPreference {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "email_application_updates", nullable = false) private boolean emailApplicationUpdates = true;
    @Column(name = "email_interviews", nullable = false) private boolean emailInterviews = true;
    @Column(name = "email_messages", nullable = false) private boolean emailMessages = true;
    @Column(name = "email_weekly_digest", nullable = false) private boolean emailWeeklyDigest;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected NotificationPreference() { }

    public NotificationPreference(Long userId) {
        this.userId = userId;
        this.updatedAt = Instant.now();
    }

    @PreUpdate @PrePersist void touch() { updatedAt = Instant.now(); }

    public boolean allows(EmailCategory c) {
        return switch (c) {
            case ACCOUNT -> true;
            case APPLICATION_UPDATES -> emailApplicationUpdates;
            case INTERVIEWS -> emailInterviews;
            case MESSAGES -> emailMessages;
            case WEEKLY_DIGEST -> emailWeeklyDigest;
        };
    }

    public void update(boolean applications, boolean interviews, boolean messages, boolean digest) {
        this.emailApplicationUpdates = applications;
        this.emailInterviews = interviews;
        this.emailMessages = messages;
        this.emailWeeklyDigest = digest;
    }

    public Long getUserId() { return userId; }
    public boolean isEmailApplicationUpdates() { return emailApplicationUpdates; }
    public boolean isEmailInterviews() { return emailInterviews; }
    public boolean isEmailMessages() { return emailMessages; }
    public boolean isEmailWeeklyDigest() { return emailWeeklyDigest; }
}
