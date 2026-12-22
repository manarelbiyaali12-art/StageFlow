package dev.stageflow.mail;

import dev.stageflow.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Entry point for every e-mail: writes it to the outbox inside the caller's transaction. */
@Service
public class EmailOutboxService {

    private final OutboxEmailRepository repository;
    private final NotificationPreferenceService preferences;

    public EmailOutboxService(OutboxEmailRepository repository, NotificationPreferenceService preferences) {
        this.repository = repository;
        this.preferences = preferences;
    }

    /**
     * Queues an e-mail unless the user opted out of this category or an e-mail with the same
     * dedup key already exists. Returns true if queued.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean enqueue(User recipient, EmailCategory category, EmailMessage message, String dedupKey) {
        if (category != EmailCategory.ACCOUNT && !preferences.allows(recipient.getId(), category)) {
            return false;
        }
        return enqueue(recipient.getId(), recipient.getEmail(), category, message, dedupKey);
    }

    /** For recipients that may not have an account yet (e.g. a recruiter invitation). */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean enqueue(Long recipientId, String email, EmailCategory category, EmailMessage message, String dedupKey) {
        if (dedupKey != null && repository.existsByDedupKey(dedupKey)) {
            return false;
        }
        repository.save(new OutboxEmail(recipientId, email, category, message, dedupKey));
        return true;
    }
}
