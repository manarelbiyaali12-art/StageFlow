package dev.stageflow.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.stageflow.privacy.AccountErasureService;
import dev.stageflow.privacy.RetentionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/** Personal-data rights: export, deletion with grace period, irreversible anonymisation, retention. Real MySQL. */
class PrivacyLifecycleIntegrationTest extends AbstractIntegrationTest {

    @Autowired AccountErasureService erasure;
    @Autowired RetentionService retention;

    private Long idOf(String email) { return jdbc.queryForObject("select id from users where email = ?", Long.class, email); }

    @Test
    void exportContainsMyDataAndNoSecrets() throws Exception {
        String email = uniqueEmail("export");
        Session s = registerVerified(email, "STUDENT", null);
        String json = mvc.perform(get("/api/v1/account/data-export").cookie(s.access()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.email").value(email))
                .andExpect(jsonPath("$.formatVersion").value(1))
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContain("password_hash").doesNotContain("token_hash").doesNotContain("$2a$");
        assertThat(jdbc.queryForObject("select count(*) from audit_logs where actor_id = ? and action = 'DATA_EXPORTED'", Integer.class, idOf(email))).isEqualTo(1);
    }

    @Test
    void exportNeverContainsAnotherUsersData() throws Exception {
        String mine = uniqueEmail("iso-a");
        Session a = registerVerified(mine, "STUDENT", null);
        String other = uniqueEmail("iso-b");
        registerVerified(other, "STUDENT", null);
        String json = mvc.perform(get("/api/v1/account/data-export").cookie(a.access()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formatVersion").value(1))
                .andExpect(jsonPath("$.account.email").value(mine))
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContain(other);
        assertThat(jdbc.queryForObject("select count(*) from audit_logs where actor_id = ? and action = 'DATA_EXPORTED'", Integer.class, idOf(mine))).isEqualTo(1);
    }

    @Test
    void exportRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/v1/account/data-export")).andExpect(status().isUnauthorized());
    }

    @Test
    void deletionNeedsThePassword_canBeCancelled_andIsScheduledAfterTheGracePeriod() throws Exception {
        String email = uniqueEmail("del");
        Session s = registerVerified(email, "STUDENT", null);
        mvc.perform(post("/api/v1/account/deletion").with(csrf()).cookie(s.access()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"WrongPassword1\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/account/deletion").with(csrf()).cookie(s.access()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"Password123\"}")).andExpect(status().isAccepted()).andExpect(jsonPath("$.requested").value(true));
        mvc.perform(get("/api/v1/account/deletion").cookie(s.access())).andExpect(jsonPath("$.requested").value(true));
        mvc.perform(delete("/api/v1/account/deletion").with(csrf()).cookie(s.access())).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/account/deletion").cookie(s.access())).andExpect(jsonPath("$.requested").value(false));
        assertThat(erasure.dueForAnonymisation()).doesNotContain(idOf(email));
    }

    @Test
    void anonymisationRemovesThePerson_endsEverySession_andKeepsTheRowsOthersRelyOn() throws Exception {
        String email = uniqueEmail("anon");
        Session s = registerVerified(email, "STUDENT", null);
        Long id = idOf(email);
        jdbc.update("update student_profiles set headline = 'Secret headline', bio = 'Secret bio' where user_id = ?", id);
        jdbc.update("insert into email_outbox (recipient_id, recipient_email, category, subject, body_text, body_html, status, attempts, next_attempt_at, created_at) "
                + "values (?, ?, 'ACCOUNT', 's', 'b', 'h', 'SENT', 0, now(6), now(6))", id, email);
        mvc.perform(post("/api/v1/account/deletion").with(csrf()).cookie(s.access()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"Password123\"}")).andExpect(status().isAccepted());
        jdbc.update("update users set deletion_scheduled_at = now(6) - interval 1 minute where id = ?", id);
        assertThat(erasure.dueForAnonymisation()).contains(id);

        erasure.anonymize(id);

        assertThat(jdbc.queryForObject("select email from users where id = ?", String.class, id)).isEqualTo("deleted-" + id + "@deleted.invalid");
        assertThat(jdbc.queryForObject("select full_name from users where id = ?", String.class, id)).isEqualTo("Deleted user");
        assertThat(jdbc.queryForObject("select headline from student_profiles where user_id = ?", String.class, id)).isNull();
        assertThat(jdbc.queryForObject("select bio from student_profiles where user_id = ?", String.class, id)).isNull();
        assertThat(jdbc.queryForObject("select count(*) from email_outbox where recipient_email = ?", Integer.class, email)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from user_sessions where user_id = ? and revoked_at is null", Integer.class, id)).isZero();
        mvc.perform(get("/api/v1/account/sessions").cookie(s.access())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"Password123\"}".formatted(email))).andExpect(status().isUnauthorized());
        // idempotent
        erasure.anonymize(id);
        assertThat(jdbc.queryForObject("select count(*) from audit_logs where target_id = ? and action = 'ACCOUNT_ANONYMIZED'", Integer.class, id)).isEqualTo(1);
    }

    @Test
    void adminsCannotDeleteTheirAccountFromTheApp() throws Exception {
        String email = uniqueEmail("admin-del");
        Session admin = registerVerified(email, "STUDENT", null);
        jdbc.update("update users set role = 'ADMIN' where email = ?", email); // the principal's role is reloaded from the DB on every request
        mvc.perform(post("/api/v1/account/deletion").with(csrf()).cookie(admin.access()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"Password123\"}")).andExpect(status().isConflict());
    }

    @Test
    void retentionDeletesOldReadNotificationsButKeepsRecentOnes() {
        String email = uniqueEmail("ret");
        try {
            registerVerifiedQuiet(email);
        } catch (Exception e) { throw new IllegalStateException(e); }
        Long id = idOf(email);
        jdbc.update("insert into notifications (recipient_id, type, title, body, read_at, created_at) values (?, 'X', 'old', 'b', now(6) - interval 200 day, now(6) - interval 201 day)", id);
        jdbc.update("insert into notifications (recipient_id, type, title, body, read_at, created_at) values (?, 'X', 'recent', 'b', now(6) - interval 1 day, now(6) - interval 2 day)", id);
        retention.run();
        assertThat(jdbc.queryForList("select title from notifications where recipient_id = ? and title in ('old','recent')", String.class, id)).containsExactly("recent");
    }

    private void registerVerifiedQuiet(String email) throws Exception { registerVerified(email, "STUDENT", null); }
}
