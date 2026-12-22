package dev.stageflow.mail;

import java.time.Instant;
import java.util.List;

import dev.stageflow.config.AppProperties;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sends due outbox e-mails every few seconds. Each e-mail is handled in its own short transaction
 * (a slow SMTP server never holds a DB transaction open for a whole batch).
 */
@Component
public class EmailDispatcher {

    private static final Logger log = LoggerFactory.getLogger(EmailDispatcher.class);
    /** How long a dispatcher owns an e-mail it is sending. Must exceed the SMTP timeout. */
    static final java.time.Duration LEASE = java.time.Duration.ofMinutes(2);

    private final OutboxEmailRepository repository;
    private final ObjectProvider<JavaMailSender> mailSender;
    private final AppProperties props;
    private final TransactionTemplate tx;

    public EmailDispatcher(OutboxEmailRepository repository, ObjectProvider<JavaMailSender> mailSender,
                           AppProperties props, TransactionTemplate tx) {
        this.repository = repository;
        this.mailSender = mailSender;
        this.props = props;
        this.tx = tx;
    }

    @org.springframework.beans.factory.annotation.Value("${STAGEFLOW_LOCALMAIL_RESTRICTED:false}")
    private boolean restricted;
    @org.springframework.beans.factory.annotation.Value("${stageflow.local-mail.allowed:}")
    private String allowed;
    @org.springframework.beans.factory.annotation.Value("${stageflow.local-mail.since:0}")
    private long since;

    private boolean eligible(OutboxEmail email) {
        if (!restricted) return true;
        return since > 0 && email.getCreatedAt().isAfter(Instant.ofEpochMilli(since))
            && (email.isSignupVerification() || java.util.Arrays.stream(allowed.split(","))
                .anyMatch(address -> address.trim().equalsIgnoreCase(email.getRecipientEmail())));
    }

    @Scheduled(initialDelayString = "PT10S", fixedDelayString = "${stageflow.app.mail-dispatch-interval:PT5S}")
    public void dispatchDue() {
        if (!props.mailDispatchEnabled()) return;
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            log.warn("E-mail dispatch enabled but no SMTP server is configured (spring.mail.host)");
            return;
        }
        Instant now = Instant.now();
        List<Long> ids = repository.findDueIds(now, PageRequest.of(0, 20));
        for (Long id : ids) {
            // 1) claim (atomic, short tx)  2) SMTP outside any DB transaction  3) record the outcome (short tx)
            Instant claimTime = Instant.now();
            if (repository.claim(id, claimTime, claimTime.plus(LEASE)) == 0) continue; // another dispatcher owns it
            OutboxEmail email = repository.findById(id).orElse(null);
            if (email == null) continue;
            if (!eligible(email)) {
                tx.executeWithoutResult(status -> repository.findById(id).ifPresent(OutboxEmail::suppressLocalDelivery));
                continue;
            }
            String error = trySend(sender, email);
            tx.executeWithoutResult(status -> repository.findById(id).ifPresent(e -> {
                if (error == null) e.markSent(); else e.markFailed(error);
            }));
            if (error != null) {
                log.warn("E-mail {} to {} failed (attempt {}): {}", id, mask(email.getRecipientEmail()), email.getAttempts() + 1, abbreviate(error));
            }
        }
    }

    /** @return null on success, otherwise a short error description (never the e-mail body) */
    private String trySend(JavaMailSender sender, OutboxEmail email) {
        try {
            MimeMessage mime = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
            helper.setFrom(props.mailFrom());
            helper.setTo(email.getRecipientEmail());
            helper.setSubject(email.getSubject());
            helper.setText(email.getBodyText(), email.getBodyHtml());
            sender.send(mime);
            return null;
        } catch (Exception e) {
            // SMTP exceptions may contain recipient addresses, credentials or server-supplied content.
            return e.getClass().getSimpleName();
        }
    }

    private static String abbreviate(String s) { return s.length() > 200 ? s.substring(0, 200) + "…" : s; }

    /** Logs never contain full e-mail addresses (personal data). */
    static String mask(String email) {
        int at = email.indexOf('@');
        return at <= 1 ? "***" : email.charAt(0) + "***" + email.substring(at);
    }
}
