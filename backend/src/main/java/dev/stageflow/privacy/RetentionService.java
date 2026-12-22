package dev.stageflow.privacy;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Deletes data that has outlived its purpose, in small batches (a huge DELETE would hold locks for a long time).
 * Every window comes from {@link PrivacyProperties}; 0 disables that cleanup. Logs counts only, never content.
 */
@Service
public class RetentionService {

    private static final Logger log = LoggerFactory.getLogger(RetentionService.class);
    static final int BATCH = 2000;

    private final JdbcTemplate jdbc;
    private final PrivacyProperties props;
    private final Clock clock;

    public RetentionService(JdbcTemplate jdbc, PrivacyProperties props, Clock clock) {
        this.jdbc = jdbc;
        this.props = props;
        this.clock = clock;
    }

    /** @return total rows deleted or scrubbed */
    public int run() {
        Instant now = clock.instant();
        int total = 0;
        total += purge("read notifications", "delete from notifications where read_at is not null and read_at < ? limit " + BATCH, props.readNotificationDays(), now);
        total += purge("old notifications", "delete from notifications where created_at < ? limit " + BATCH, props.notificationMaxAgeDays(), now);
        total += purge("audit logs", "delete from audit_logs where created_at < ? limit " + BATCH, props.auditLogDays(), now);
        total += purge("sent e-mails", "delete from email_outbox where status = 'SENT' and sent_at < ? limit " + BATCH, props.sentEmailDays(), now);
        // FAILED e-mails: content is scrubbed first (it may hold a live link), the row is deleted afterwards
        total += purge("failed e-mail bodies", "update email_outbox set body_text = '', body_html = '' where status = 'FAILED' "
                + "and created_at < ? and (body_text <> '' or body_html <> '') limit " + BATCH, Math.min(props.failedEmailDays(), 7), now);
        total += purge("failed e-mails", "delete from email_outbox where status = 'FAILED' and created_at < ? limit " + BATCH, props.failedEmailDays(), now);
        return total;
    }

    private int purge(String what, String sql, int days, Instant now) {
        if (days <= 0) return 0;
        Timestamp cutoff = Timestamp.from(now.minus(Duration.ofDays(days)));
        int sum = 0;
        int n;
        do {
            n = jdbc.update(sql, cutoff);
            sum += n;
        } while (n >= BATCH);
        if (sum > 0) log.info("Retention: {} -> {} rows", what, sum);
        return sum;
    }
}
