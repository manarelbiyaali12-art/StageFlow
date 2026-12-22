package dev.stageflow.realtime;

import dev.stageflow.auth.SessionsRevokedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Closes realtime streams when their session ends. AFTER_COMMIT: a rolled-back revocation must not cut anybody off, and a
 * committed one must not leave an open stream behind. (fallbackExecution: also fires when published outside a transaction.)
 */
@Component
public class SessionRevocationListener {

    private final SseHub hub;

    public SessionRevocationListener(SseHub hub) {
        this.hub = hub;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(SessionsRevokedEvent e) {
        if (e.sessionId() != null) {
            hub.closeSession(e.sessionId());
        } else if (e.userId() != null) {
            hub.closeUser(e.userId(), e.keepSessionId());
        }
    }
}
