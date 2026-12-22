package dev.stageflow.mail;

import dev.stageflow.config.AppProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/**
 * Renders e-mails. Every dynamic value is HTML-escaped (an offer title like "<script>" stays text).
 * Kept in Java (no template engine) because the layouts are tiny; a Thymeleaf dependency would add little.
 */
@Component
public class EmailTemplates {

    private final AppProperties app;

    public EmailTemplates(AppProperties app) {
        this.app = app;
    }

    public EmailMessage verifyEmail(String name, String rawToken) {
        String link = app.link("/verify-email?token=" + rawToken);
        return render("Confirm your StageFlow e-mail address", name,
                "Welcome to StageFlow! Please confirm your e-mail address to activate your account. The link is valid for 24 hours.",
                "Confirm my e-mail", link, "If you did not create an account, you can ignore this e-mail.");
    }

    public EmailMessage resetPassword(String name, String rawToken) {
        String link = app.link("/reset-password?token=" + rawToken);
        return render("Reset your StageFlow password", name,
                "We received a request to reset your password. This link is valid for 30 minutes and can be used once.",
                "Choose a new password", link, "If you did not ask for this, ignore this e-mail: your password stays unchanged.");
    }

    public EmailMessage invitation(String companyName, String inviterName, String rawToken) {
        String link = app.link("/invitations/accept?token=" + rawToken);
        return render("You are invited to join " + companyName + " on StageFlow", null,
                inviterName + " invited you to join the recruiting team of " + companyName + " on StageFlow. The invitation is valid for 7 days.",
                "Accept the invitation", link, "If you don't know this company, ignore this e-mail.");
    }

    /** Generic notification e-mail (application updates, interviews, messages). */
    public EmailMessage notification(String name, String title, String body, String path) {
        return render(title, name, body == null ? title : body, "Open StageFlow", app.link(path == null ? "/" : path),
                "You can change which e-mails you receive in your notification settings.");
    }

    public EmailMessage weeklyDigest(String name, java.util.List<String[]> offers) {
        StringBuilder text = new StringBuilder("New internships that match your profile this week:\n\n");
        StringBuilder items = new StringBuilder("<ul style=\"padding-left:18px;margin:0\">");
        for (String[] o : offers) { // {title, company, score, path}
            text.append("- ").append(o[0]).append(" — ").append(o[1]).append(" (match ").append(o[2]).append(")\n  ").append(app.link(o[3])).append('\n');
            items.append("<li style=\"margin:6px 0\"><a href=\"").append(esc(app.link(o[3]))).append("\" style=\"color:#3a36b0\">")
                    .append(esc(o[0])).append("</a> — ").append(esc(o[1])).append(" <span style=\"color:#6b7085\">(match ").append(esc(o[2])).append(")</span></li>");
        }
        items.append("</ul>");
        text.append("\nUnsubscribe from the weekly digest in your notification settings: ").append(app.link("/settings"));
        String html = layout("Your weekly StageFlow digest", name, "<p style=\"margin:0 0 12px\">New internships that match your profile this week:</p>" + items,
                "Explore internships", app.link("/student/explore"), "You receive this because you enabled the weekly digest. Disable it in your notification settings.");
        return new EmailMessage("Your weekly StageFlow digest", text.toString(), html);
    }

    private EmailMessage render(String subject, String name, String paragraph, String cta, String link, String footer) {
        String text = (name == null ? "Hello,\n\n" : "Hello " + name + ",\n\n") + paragraph + "\n\n" + cta + ": " + link + "\n\n" + footer + "\n\n— StageFlow";
        String html = layout(subject, name, "<p style=\"margin:0\">" + esc(paragraph) + "</p>", cta, link, footer);
        return new EmailMessage(subject, text, html);
    }

    private String layout(String title, String name, String contentHtml, String cta, String link, String footer) {
        return """
                <!doctype html><html><body style="margin:0;background:#faf9f6;font-family:Inter,Segoe UI,Arial,sans-serif;color:#0e1222">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0"><tr><td align="center" style="padding:32px 16px">
                <table role="presentation" width="560" cellpadding="0" cellspacing="0" style="max-width:560px;background:#ffffff;border:1px solid #e6e4de;border-radius:16px">
                <tr><td style="padding:28px 32px 8px;font-weight:800;font-size:20px">Stage<span style="color:#3a36b0">Flow</span></td></tr>
                <tr><td style="padding:8px 32px 0"><h1 style="font-size:20px;margin:0 0 12px">%s</h1>
                <p style="margin:0 0 12px">%s</p>%s
                <p style="margin:24px 0"><a href="%s" style="background:#3a36b0;color:#ffffff;text-decoration:none;padding:12px 20px;border-radius:10px;font-weight:600;display:inline-block">%s</a></p>
                <p style="font-size:12px;color:#6b7085;margin:0 0 6px">Or copy this link: %s</p></td></tr>
                <tr><td style="padding:16px 32px 28px;font-size:12px;color:#6b7085">%s</td></tr>
                </table></td></tr></table></body></html>
                """.formatted(esc(title), name == null ? "Hello," : "Hello " + esc(name) + ",", contentHtml, esc(link), esc(cta), esc(link), esc(footer));
    }

    private static String esc(String s) {
        return s == null ? "" : HtmlUtils.htmlEscape(s);
    }
}
