package dev.stageflow.mail;

import java.time.Instant;

import jakarta.persistence.*;

@Entity
@Table(name = "email_outbox")
public class OutboxEmail {

    public enum Status { PENDING, SENT, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recipient_id") private Long recipientId;
    @Column(name = "recipient_email", nullable = false) private String recipientEmail;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 40) private EmailCategory category;
    @Column(nullable = false, length = 200) private String subject;
    @Column(name = "body_text", nullable = false, columnDefinition = "TEXT") private String bodyText;
    @Column(name = "body_html", nullable = false, columnDefinition = "MEDIUMTEXT") private String bodyHtml;
    @Column(name = "dedup_key", length = 190) private String dedupKey;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private Status status = Status.PENDING;
    @Column(nullable = false) private int attempts;
    @Column(name = "last_error", length = 500) private String lastError;
    @Column(name = "next_attempt_at", nullable = false) private Instant nextAttemptAt;
    /** Lease: while in the future, one dispatcher owns this row and nobody else may send it (V8). */
    @Column(name = "claimed_until") private Instant claimedUntil;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "sent_at") private Instant sentAt;

    // A fresh key per issuance keeps resends distinct without storing the token in the key.
    private static final String VERIFICATION_PREFIX = "signup-verification:";

    public static String verificationKey(dev.stageflow.user.Role role) {
        if (role != dev.stageflow.user.Role.STUDENT && role != dev.stageflow.user.Role.RECRUITER) return null;
        return VERIFICATION_PREFIX + java.util.UUID.randomUUID();
    }

    boolean isSignupVerification() {
        return category == EmailCategory.ACCOUNT && recipientId != null
                && dedupKey != null && dedupKey.startsWith(VERIFICATION_PREFIX);
    }

    protected OutboxEmail() { }

    public OutboxEmail(Long recipientId, String recipientEmail, EmailCategory category, EmailMessage message, String dedupKey) {
        this.recipientId = recipientId;
        this.recipientEmail = recipientEmail;
        this.category = category;
        this.subject = message.subject().length() > 200 ? message.subject().substring(0, 200) : message.subject();
        this.bodyText = message.text();
        this.bodyHtml = message.html();
        this.dedupKey = dedupKey;
        this.createdAt = this.nextAttemptAt = Instant.now();
    }

    /**
     * Once delivered, the body is useless and sensitive (verification / reset links carry a live token): scrub it.
     * Subject, category and timestamps stay for diagnostics until the retention job deletes the row.
     */
    public void markSent() {
        status = Status.SENT;
        sentAt = Instant.now();
        lastError = null;
        claimedUntil = null;
        bodyText = "";
        bodyHtml = "";
    }

    /** Removes the content of a row that will never be sent (FAILED) once its retention window is over. */
    public void scrubBody() { bodyText = ""; bodyHtml = ""; }

    void suppressLocalDelivery() {
        status = Status.FAILED;
        claimedUntil = null;
        lastError = "Blocked by local delivery policy";
        scrubBody();
    }

    /** Exponential-ish backoff: 1 min, 5 min, 30 min, 2 h, then FAILED. */
    public void markFailed(String error) {
        attempts++;
        claimedUntil = null; // release the lease: backoff (next_attempt_at) governs the next try
        lastError = error == null ? "unknown" : error.substring(0, Math.min(500, error.length()));
        long[] backoffMinutes = {1, 5, 30, 120};
        if (attempts > backoffMinutes.length) {
            status = Status.FAILED;
        } else {
            nextAttemptAt = Instant.now().plusSeconds(backoffMinutes[attempts - 1] * 60);
        }
    }

    public Long getId() { return id; }
    public Long getRecipientId() { return recipientId; }
    public String getRecipientEmail() { return recipientEmail; }
    public EmailCategory getCategory() { return category; }
    public String getSubject() { return subject; }
    public String getBodyText() { return bodyText; }
    public String getBodyHtml() { return bodyHtml; }
    public String getDedupKey() { return dedupKey; }
    public Status getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSentAt() { return sentAt; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
}
