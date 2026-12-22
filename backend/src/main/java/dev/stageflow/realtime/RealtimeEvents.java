package dev.stageflow.realtime;

import java.util.Collection;

/** Domain events published inside transactions and pushed to browsers only AFTER commit. */
public final class RealtimeEvents {

    private RealtimeEvents() { }

    public record NotificationCreated(Long recipientId, Object notification) { }

    public record MessageCreated(Collection<Long> recipientIds, Long conversationId, Long messageId, Long senderId,
                                 String senderName, String body, java.time.Instant sentAt) { }
}
