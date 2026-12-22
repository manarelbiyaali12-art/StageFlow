package dev.stageflow.privacy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Daily housekeeping. Separate bean so each anonymisation runs in its own transaction (calls go through the Spring proxy). */
@Component
public class PrivacyScheduler {

    private static final Logger log = LoggerFactory.getLogger(PrivacyScheduler.class);

    private final AccountErasureService erasure;
    private final RetentionService retention;

    public PrivacyScheduler(AccountErasureService erasure, RetentionService retention) {
        this.erasure = erasure;
        this.retention = retention;
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "UTC")
    public void daily() {
        for (Long id : erasure.dueForAnonymisation()) {
            try {
                erasure.anonymize(id);
            } catch (RuntimeException e) {
                log.error("Anonymisation of user {} failed; it will be retried tomorrow", id, e);
            }
        }
        try {
            retention.run();
        } catch (RuntimeException e) {
            log.error("Retention run failed", e);
        }
    }
}
