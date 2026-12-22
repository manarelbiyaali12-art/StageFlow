package dev.stageflow.messaging;

import java.time.Instant;
import java.util.List;

import dev.stageflow.application.Application;
import dev.stageflow.application.ApplicationRepository;
import dev.stageflow.company.CompanyMemberRepository;
import dev.stageflow.notification.NotificationService;
import dev.stageflow.notification.NotificationType;
import dev.stageflow.security.AuthUser;
import dev.stageflow.shared.exception.ForbiddenException;
import dev.stageflow.shared.exception.NotFoundException;
import dev.stageflow.user.Role;
import dev.stageflow.user.User;
import dev.stageflow.user.UserRepository;
import dev.stageflow.realtime.RealtimeEvents.MessageCreated;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MessagingService {

    public record ConversationSummary(Long id, Long applicationId, String offerTitle, String counterpartName,
                                      String counterpartSubtitle, String lastMessage, Instant lastMessageAt, boolean unread) { }

    public record MessageDto(Long id, Long senderId, String senderName, boolean mine, String body, Instant sentAt) { }

    public record Thread(ConversationSummary conversation, List<MessageDto> messages) { }

    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final ApplicationRepository applications;
    private final CompanyMemberRepository members;
    private final UserRepository users;
    private final NotificationService notifications;
    private final ApplicationEventPublisher events;

    public MessagingService(ConversationRepository conversations, MessageRepository messages, ApplicationRepository applications,
                            CompanyMemberRepository members, UserRepository users, NotificationService notifications,
                            ApplicationEventPublisher events) {
        this.conversations = conversations;
        this.messages = messages;
        this.applications = applications;
        this.members = members;
        this.users = users;
        this.notifications = notifications;
        this.events = events;
    }

    /** Opens (or returns) the conversation attached to an application, after checking participation. */
    @Transactional
    public ConversationSummary open(AuthUser user, Long applicationId) {
        Application a = applications.findDetailedById(applicationId).orElseThrow(() -> new NotFoundException("Application not found."));
        requireParticipant(user, a);
        Conversation c = conversations.findByApplicationId(applicationId).orElseGet(() -> conversations.save(new Conversation(a)));
        return summary(user, conversations.findDetailedById(c.getId()).orElseThrow());
    }

    @Transactional(readOnly = true)
    public List<ConversationSummary> list(AuthUser user) {
        List<Conversation> list = switch (user.role()) {
            case STUDENT -> conversations.findForStudent(user.id());
            case RECRUITER -> members.findByUserId(user.id()).map(m -> conversations.findForCompany(m.getCompany().getId())).orElse(List.of());
            case ADMIN -> List.of(); // admins moderate content, they do not read private messages
        };
        return list.stream().filter(c -> c.getLastMessageAt() != null).map(c -> summary(user, c)).toList();
    }

    @Transactional
    public Thread thread(AuthUser user, Long conversationId) {
        Conversation c = load(user, conversationId);
        if (user.role() == Role.STUDENT) c.setStudentLastReadAt(Instant.now());
        else c.setCompanyLastReadAt(Instant.now());
        List<MessageDto> msgs = messages.findByConversationIdOrderBySentAtAsc(c.getId()).stream()
                .map(m -> new MessageDto(m.getId(), m.getSender().getId(), m.getSender().getFullName(),
                        m.getSender().getId().equals(user.id()), m.getBody(), m.getSentAt())).toList();
        return new Thread(summary(user, c), msgs);
    }

    @Transactional
    public MessageDto send(AuthUser user, Long conversationId, String body) {
        Conversation c = load(user, conversationId);
        User sender = users.getReferenceById(user.id());
        Message m = messages.save(new Message(c, sender, body.trim()));
        c.setLastMessageAt(m.getSentAt());
        Application a = c.getApplication();
        String link;
        List<User> recipients;
        if (user.role() == Role.STUDENT) {
            c.setStudentLastReadAt(m.getSentAt());
            recipients = members.findByCompanyId(a.getOffer().getCompany().getId()).stream().map(cm -> cm.getUser()).toList();
            link = "/recruiter/messages/" + c.getId();
        } else {
            c.setCompanyLastReadAt(m.getSentAt());
            recipients = List.of(a.getStudent().getUser());
            link = "/student/messages/" + c.getId();
        }
        for (User r : recipients) {
            notifications.notify(r, NotificationType.NEW_MESSAGE, "New message from " + user.fullName(),
                    preview(body), link);
        }
        // real-time push to the other participants and to the sender's other tabs (after commit)
        java.util.Set<Long> pushTo = new java.util.HashSet<>();
        recipients.forEach(r -> pushTo.add(r.getId()));
        pushTo.add(user.id());
        events.publishEvent(new MessageCreated(pushTo, c.getId(), m.getId(), user.id(), user.fullName(), m.getBody(), m.getSentAt()));
        return new MessageDto(m.getId(), user.id(), user.fullName(), true, m.getBody(), m.getSentAt());
    }

    private Conversation load(AuthUser user, Long conversationId) {
        Conversation c = conversations.findDetailedById(conversationId).orElseThrow(() -> new NotFoundException("Conversation not found."));
        requireParticipant(user, c.getApplication());
        return c;
    }

    private void requireParticipant(AuthUser user, Application a) {
        boolean ok = switch (user.role()) {
            case STUDENT -> a.getStudent().getUser().getId().equals(user.id());
            case RECRUITER -> members.findByUserId(user.id())
                    .map(m -> m.getCompany().getId().equals(a.getOffer().getCompany().getId())).orElse(false);
            case ADMIN -> false;
        };
        if (!ok) throw new ForbiddenException("not-participant", "You are not a participant of this conversation.");
    }

    private ConversationSummary summary(AuthUser user, Conversation c) {
        Application a = c.getApplication();
        boolean student = user.role() == Role.STUDENT;
        Instant lastRead = student ? c.getStudentLastReadAt() : c.getCompanyLastReadAt();
        var last = messages.findFirstByConversationIdOrderBySentAtDesc(c.getId());
        boolean unread = last.isPresent() && !last.get().getSender().getId().equals(user.id())
                && (lastRead == null || last.get().getSentAt().isAfter(lastRead));
        return new ConversationSummary(c.getId(), a.getId(), a.getOffer().getTitle(),
                student ? a.getOffer().getCompany().getName() : a.getStudent().getUser().getFullName(),
                student ? "Recruiting team" : a.getStudent().getHeadline(),
                last.map(m -> preview(m.getBody())).orElse(null), c.getLastMessageAt(), unread);
    }

    private static String preview(String body) {
        String s = body.strip().replaceAll("\\s+", " ");
        return s.length() > 120 ? s.substring(0, 117) + "..." : s;
    }
}
