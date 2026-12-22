package dev.stageflow.notification;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;

import dev.stageflow.mail.EmailCategory;
import dev.stageflow.mail.EmailOutboxService;
import dev.stageflow.mail.EmailTemplates;
import dev.stageflow.realtime.RealtimeEvents.NotificationCreated;
import dev.stageflow.shared.exception.NotFoundException;
import dev.stageflow.shared.web.PageResponse;
import dev.stageflow.user.User;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * One place where every notification is created. It (1) persists it (source of truth),
 * (2) queues an e-mail if the user's preferences allow it, (3) publishes an event pushed in real time after commit.
 */
@Service
public class NotificationService {

    public record NotificationDto(Long id, NotificationType type, String title, String body, String link,
                                  Instant readAt, Instant createdAt) {
        static NotificationDto from(Notification n) {
            return new NotificationDto(n.getId(), n.getType(), n.getTitle(), n.getBody(), n.getLink(), n.getReadAt(), n.getCreatedAt());
        }
    }

    private final NotificationRepository repository;
    private final EmailOutboxService outbox;
    private final EmailTemplates templates;
    private final ApplicationEventPublisher events;

    public NotificationService(NotificationRepository repository, EmailOutboxService outbox, EmailTemplates templates,
                               ApplicationEventPublisher events) {
        this.repository = repository;
        this.outbox = outbox;
        this.templates = templates;
        this.events = events;
    }

    /** Called by other modules inside their own transaction (the notification commits with the action). */
    @Transactional
    public void notify(User recipient, NotificationType type, String title, String body, String link) {
        Notification n = repository.save(new Notification(recipient, type, title, body, link));
        EmailCategory category = emailCategory(type);
        if (category != null) {
            outbox.enqueue(recipient, category, templates.notification(recipient.getFullName(), title, body, link), dedupKey(n, recipient));
        }
        events.publishEvent(new NotificationCreated(recipient.getId(), NotificationDto.from(n)));
    }

    @Transactional
    public void notifyAll(Collection<User> recipients, NotificationType type, String title, String body, String link) {
        recipients.forEach(r -> notify(r, type, title, body, link));
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationDto> list(Long userId, int page, int size) {
        return PageResponse.of(repository.findByRecipientIdOrderByCreatedAtDesc(userId, PageRequest.of(page, Math.min(size, 50))),
                NotificationDto::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return repository.countByRecipientIdAndReadAtIsNull(userId);
    }

    @Transactional
    public void markRead(Long userId, Long id) {
        repository.findByIdAndRecipientId(id, userId).orElseThrow(() -> new NotFoundException("Notification not found.")).markRead();
    }

    @Transactional
    public void markAllRead(Long userId) {
        repository.markAllRead(userId, Instant.now());
    }

    static EmailCategory emailCategory(NotificationType type) {
        return switch (type) {
            case APPLICATION_RECEIVED, APPLICATION_STATUS_CHANGED, APPLICATION_WITHDRAWN, FAVORITE_EXPIRING -> EmailCategory.APPLICATION_UPDATES;
            case INTERVIEW_SCHEDULED, INTERVIEW_UPDATED, INTERVIEW_CANCELLED, INTERVIEW_CONFIRMED, INTERVIEW_RESCHEDULE_REQUESTED,
                 INTERVIEW_REMINDER -> EmailCategory.INTERVIEWS;
            case NEW_MESSAGE -> EmailCategory.MESSAGES;
            case OFFER_MODERATED, COMPANY_VERIFIED -> EmailCategory.ACCOUNT;
            case ACCOUNT -> null; // in-app only
        };
    }

    /** Chat messages: at most one e-mail per conversation and recipient every 30 minutes (no inbox flooding). */
    private static String dedupKey(Notification n, User recipient) {
        if (n.getType() == NotificationType.NEW_MESSAGE) {
            long bucket = n.getCreatedAt().truncatedTo(ChronoUnit.MINUTES).getEpochSecond() / 1800;
            return "msg:" + recipient.getId() + ":" + n.getLink() + ":" + bucket;
        }
        return "notif:" + n.getId();
    }
}
