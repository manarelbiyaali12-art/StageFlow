package dev.stageflow.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import dev.stageflow.interview.InterviewReminderJob;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/** E-mail preferences, de-duplication and the interview reminder job. */
class NotificationIntegrationTest extends AbstractIntegrationTest {

    @Autowired InterviewReminderJob reminderJob;

    @Test
    void preferencesControlNotificationEmails() throws Exception {
        Session recruiter = registerVerified(uniqueEmail("r"), "RECRUITER", "Prefs Co");
        Session student = registerVerified(uniqueEmail("s"), "STUDENT", null);

        mvc.perform(get("/api/v1/notification-preferences").cookie(student.access())).andExpect(status().isOk())
                .andExpect(jsonPath("$.emailApplicationUpdates").value(true)).andExpect(jsonPath("$.emailWeeklyDigest").value(false));
        mvc.perform(put("/api/v1/notification-preferences").with(csrf()).cookie(student.access()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"emailApplicationUpdates\":false,\"emailInterviews\":true,\"emailMessages\":true,\"emailWeeklyDigest\":true}"))
                .andExpect(status().isOk());

        Long offer = createOffer(recruiter, "Prefs offer", true);
        Long app = idFrom(mvc.perform(post("/api/v1/internships/" + offer + "/applications").with(csrf()).cookie(student.access())
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn().getResponse().getContentAsString());
        mvc.perform(patch("/api/v1/recruiter/applications/" + app + "/status").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SHORTLISTED\"}")).andExpect(status().isOk());

        // in-app notification created, but no e-mail because the student opted out of application e-mails
        mvc.perform(get("/api/v1/notifications/unread-count").cookie(student.access())).andExpect(jsonPath("$.count").value(1));
        Integer mails = jdbc.queryForObject("select count(*) from email_outbox where recipient_email = ? and category = 'APPLICATION_UPDATES'",
                Integer.class, student.email());
        assertThat(mails).isZero();
        // the recruiter (defaults) did get the "new application" e-mail
        Integer recruiterMails = jdbc.queryForObject("select count(*) from email_outbox where recipient_email = ? and category = 'APPLICATION_UPDATES'",
                Integer.class, recruiter.email());
        assertThat(recruiterMails).isEqualTo(1);
    }

    @Test
    void interviewReminderIsSentOnceWithin24Hours() throws Exception {
        Session recruiter = registerVerified(uniqueEmail("r"), "RECRUITER", "Reminder Co");
        Session student = registerVerified(uniqueEmail("s"), "STUDENT", null);
        Long offer = createOffer(recruiter, "Reminder offer", true);
        Long app = idFrom(mvc.perform(post("/api/v1/internships/" + offer + "/applications").with(csrf()).cookie(student.access())
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn().getResponse().getContentAsString());
        mvc.perform(patch("/api/v1/recruiter/applications/" + app + "/status").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SHORTLISTED\"}")).andExpect(status().isOk());
        String when = Instant.now().plus(5, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS).toString();
        mvc.perform(post("/api/v1/recruiter/applications/" + app + "/interviews").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"scheduledAt":"%s","durationMinutes":45,"mode":"ONLINE","meetingUrl":"https://meet.example.com/x"}""".formatted(when)))
                .andExpect(status().isCreated());

        reminderJob.sendReminders();
        reminderJob.sendReminders(); // second run must not remind again
        Integer reminders = jdbc.queryForObject("""
                select count(*) from notifications n join users u on u.id = n.recipient_id where u.email = ? and n.type = 'INTERVIEW_REMINDER'""",
                Integer.class, student.email());
        assertThat(reminders).isEqualTo(1);
    }
}
