package dev.stageflow.interview;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

import dev.stageflow.notification.NotificationService;
import dev.stageflow.notification.NotificationType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Every 15 min: reminds students of interviews starting within 24 h (once, thanks to reminder_sent_at). */
@Component
public class InterviewReminderJob {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("EEE d MMM HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    private final InterviewRepository interviews;
    private final NotificationService notifications;
    private final Clock clock;

    public InterviewReminderJob(InterviewRepository interviews, NotificationService notifications, Clock clock) {
        this.interviews = interviews;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT15M")
    @Transactional
    public int sendReminders() {
        Instant now = clock.instant();
        int n = 0;
        for (Interview i : interviews.dueForReminder(now, now.plus(Duration.ofHours(24)))) {
            var a = i.getApplication();
            notifications.notify(a.getStudent().getUser(), NotificationType.INTERVIEW_REMINDER,
                    "Reminder: interview with " + a.getOffer().getCompany().getName(),
                    a.getOffer().getTitle() + " — " + FMT.format(i.getScheduledAt()), "/student/interviews");
            i.markReminded(now);
            n++;
        }
        return n;
    }
}
