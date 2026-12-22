package dev.stageflow.matching;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.List;

import dev.stageflow.mail.EmailCategory;
import dev.stageflow.mail.EmailOutboxService;
import dev.stageflow.mail.EmailTemplates;
import dev.stageflow.mail.NotificationPreference;
import dev.stageflow.mail.NotificationPreferenceRepository;
import dev.stageflow.user.Role;
import dev.stageflow.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Weekly opportunities digest (opt-in). Monday 07:00 UTC. The dedup key "digest:{user}:{year}-W{week}"
 * guarantees one digest per user per week even if the job runs twice (restart, several instances).
 */
@Component
public class WeeklyDigestJob {

    private static final Logger log = LoggerFactory.getLogger(WeeklyDigestJob.class);

    private final NotificationPreferenceRepository preferences;
    private final UserRepository users;
    private final MatchingService matching;
    private final EmailOutboxService outbox;
    private final EmailTemplates templates;
    private final Clock clock;

    public WeeklyDigestJob(NotificationPreferenceRepository preferences, UserRepository users, MatchingService matching,
                           EmailOutboxService outbox, EmailTemplates templates, Clock clock) {
        this.preferences = preferences;
        this.users = users;
        this.matching = matching;
        this.outbox = outbox;
        this.templates = templates;
        this.clock = clock;
    }

    @Scheduled(cron = "${stageflow.digest.cron:0 0 7 * * MON}", zone = "UTC")
    @Transactional
    public int sendDigests() {
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        String week = today.get(IsoFields.WEEK_BASED_YEAR) + "-W" + today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        int sent = 0;
        for (NotificationPreference p : preferences.findByEmailWeeklyDigestTrue()) {
            var user = users.findById(p.getUserId()).orElse(null);
            if (user == null || user.getRole() != Role.STUDENT || !user.isActive() || !user.isEmailVerified()) continue;
            var recos = matching.recommendations(user.getId(), 5);
            if (recos.isEmpty()) continue;
            List<String[]> items = new ArrayList<>();
            recos.forEach(r -> items.add(new String[]{r.offer().title(), r.offer().company().name(), r.score() + "%", "/internships/" + r.offer().id()}));
            if (outbox.enqueue(user, EmailCategory.WEEKLY_DIGEST, templates.weeklyDigest(user.getFullName(), items), "digest:" + user.getId() + ":" + week)) {
                sent++;
            }
        }
        log.info("Weekly digest: {} e-mail(s) queued for week {}", sent, week);
        return sent;
    }
}
