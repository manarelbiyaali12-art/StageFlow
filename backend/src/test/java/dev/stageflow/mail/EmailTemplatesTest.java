package dev.stageflow.mail;

import dev.stageflow.config.AppProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EmailTemplatesTest {

    private final EmailTemplates templates = new EmailTemplates(new AppProperties("https://app.example.com/", null, true));

    @Test
    void verificationLinkUsesThePublicBaseUrlAndTheRawToken() {
        EmailMessage m = templates.verifyEmail("Amina", "tok_123");
        assertThat(m.text()).contains("https://app.example.com/verify-email?token=tok_123");
        assertThat(m.html()).contains("https://app.example.com/verify-email?token=tok_123");
    }

    @Test
    void userControlledValuesAreHtmlEscaped() {
        // A malicious company/offer/name must never inject markup into an e-mail.
        EmailMessage m = templates.invitation("<script>alert(1)</script>", "Eve <img src=x onerror=alert(1)>", "t");
        assertThat(m.html()).doesNotContain("<script>").doesNotContain("<img").contains("&lt;script&gt;");

        EmailMessage n = templates.notification("<b>Bob</b>", "Status <i>changed</i>", null, "/student/applications/1");
        assertThat(n.html()).doesNotContain("<b>Bob</b>").doesNotContain("<i>changed</i>");
    }

    @Test
    void weeklyDigestListsOffersAndPointsToAnExistingSettingsPage() {
        EmailMessage m = templates.weeklyDigest("Amina", List.<String[]>of(new String[] {"Angular <Intern>", "Atlas", "87%", "/internships/4"}));
        assertThat(m.text()).contains("Angular <Intern>").contains("https://app.example.com/internships/4")
                .contains("https://app.example.com/settings"); // REGRESSION: was /settings/notifications (no such route)
        assertThat(m.text()).doesNotContain("/settings/notifications");
        assertThat(m.html()).contains("Angular &lt;Intern&gt;");
    }
}
