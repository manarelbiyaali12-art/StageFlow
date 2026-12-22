package dev.stageflow.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Outbox hardening (v1.2.0): content with live links is scrubbed once delivered; retries end in FAILED. */
class OutboxEmailTest {

    private static OutboxEmail mail(String text) {
        return new OutboxEmail(1L, "a@b.c", EmailCategory.ACCOUNT, new EmailMessage("subj", text, "<a href='" + text + "'>l</a>"), "k");
    }

    @Test
    void bodyIsScrubbedOnceSent_butSubjectAndStatusRemain() {
        OutboxEmail e = mail("https://x/reset?token=SECRET");
        assertThat(e.getBodyText()).contains("SECRET");
        e.markSent();
        assertThat(e.getStatus()).isEqualTo(OutboxEmail.Status.SENT);
        assertThat(e.getBodyText()).isEmpty();
        assertThat(e.getBodyHtml()).isEmpty();
        assertThat(e.getSubject()).isEqualTo("subj");
    }

    @Test
    void fiveFailuresEndInFailed_andTheBodyIsKeptUntilTheRetentionScrub() {
        OutboxEmail e = mail("token=SECRET");
        for (int i = 0; i < 4; i++) {
            e.markFailed("smtp down");
            assertThat(e.getStatus()).isEqualTo(OutboxEmail.Status.PENDING);
        }
        e.markFailed("smtp down");
        assertThat(e.getStatus()).isEqualTo(OutboxEmail.Status.FAILED);
        assertThat(e.getBodyText()).contains("SECRET");
        e.scrubBody();
        assertThat(e.getBodyText()).isEmpty();
    }

    @Test
    void aNullErrorDoesNotBreakTheBackoff() {
        OutboxEmail e = mail("x");
        e.markFailed(null);
        assertThat(e.getLastError()).isEqualTo("unknown");
    }
}
