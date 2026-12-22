package dev.stageflow.privacy;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds {@code stageflow.privacy.*}. A value of 0 disables the corresponding cleanup.
 *
 * @param deletionGraceDays            days between "delete my account" and the irreversible anonymisation
 * @param readNotificationDays         read notifications older than this are deleted
 * @param notificationMaxAgeDays       any notification older than this is deleted, read or not
 * @param auditLogDays                 audit-log rows older than this are deleted (security forensics need a long window: default 1 year)
 * @param sentEmailDays                outbox rows already SENT (body already scrubbed) are deleted after this
 * @param failedEmailDays              outbox rows that FAILED are scrubbed then deleted after this
 */
@ConfigurationProperties(prefix = "stageflow.privacy")
public record PrivacyProperties(int deletionGraceDays, int readNotificationDays, int notificationMaxAgeDays,
                                int auditLogDays, int sentEmailDays, int failedEmailDays) {

    public PrivacyProperties {
        if (deletionGraceDays < 0 || readNotificationDays < 0 || notificationMaxAgeDays < 0
                || auditLogDays < 0 || sentEmailDays < 0 || failedEmailDays < 0) {
            throw new IllegalStateException("stageflow.privacy.* values must be >= 0 (0 disables a cleanup)");
        }
    }
}
