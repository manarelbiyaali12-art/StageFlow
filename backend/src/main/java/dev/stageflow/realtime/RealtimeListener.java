package dev.stageflow.realtime;

import java.util.Map;

import dev.stageflow.notification.NotificationRepository;
import dev.stageflow.realtime.RealtimeEvents.MessageCreated;
import dev.stageflow.realtime.RealtimeEvents.NotificationCreated;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * AFTER_COMMIT: a browser is never told about data that was finally rolled back.
 */
@Component
public class RealtimeListener {

    private final SseHub hub;
    private final NotificationRepository notifications;

    public RealtimeListener(SseHub hub, NotificationRepository notifications) {
        this.hub = hub;
        this.notifications = notifications;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNotification(NotificationCreated e) {
        if (hub.connectionCount(e.recipientId()) == 0) return;
        hub.sendToUser(e.recipientId(), "notification", e.notification());
        hub.sendToUser(e.recipientId(), "unread-count", Map.of("count", notifications.countByRecipientIdAndReadAtIsNull(e.recipientId())));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMessage(MessageCreated e) {
        Map<String, Object> payload = Map.of("conversationId", e.conversationId(), "messageId", e.messageId(),
                "senderId", e.senderId(), "senderName", e.senderName(), "body", e.body(), "sentAt", e.sentAt().toString());
        for (Long id : e.recipientIds()) hub.sendToUser(id, "message", payload);
    }
}
