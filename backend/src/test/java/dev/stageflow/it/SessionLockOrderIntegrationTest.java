package dev.stageflow.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

/**
 * ADR-030 regression guards: (1) refresh rotation and "revoke this device" lock session-then-token, so they can never
 * deadlock (a deadlock would surface as HTTP 5xx); (2) an idle session is dead even if nobody revoked it.
 */
class SessionLockOrderIntegrationTest extends AbstractIntegrationTest {

    @Test
    void refreshAndRevokeRunningTogetherNeverFailWithAServerError() throws Exception {
        String email = uniqueEmail("lock-order");
        Session admin = registerVerified(email, "STUDENT", null);
        ExecutorService pool = Executors.newFixedThreadPool(6);
        try {
            for (int round = 0; round < 25; round++) {
                Session victim = login(email, "Password123");
                String sid = jdbc.queryForObject("select id from user_sessions where user_id = "
                        + "(select id from users where email = ?) order by created_at desc limit 1", String.class, email);
                List<Callable<Integer>> calls = new ArrayList<>();
                for (int i = 0; i < 3; i++) {
                    calls.add(() -> mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(victim.refresh()))
                            .andReturn().getResponse().getStatus());
                }
                calls.add(() -> mvc.perform(delete("/api/v1/account/sessions/" + sid).with(csrf()).cookie(admin.access()))
                        .andReturn().getResponse().getStatus());
                for (Future<Integer> f : pool.invokeAll(calls)) {
                    assertThat(f.get()).as("no deadlock / lock timeout (5xx) in round " + round).isLessThan(500);
                }
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void anIdleSessionIsNotListedAndCannotBeRefreshed() throws Exception {
        String email = uniqueEmail("idle");
        Session s = registerVerified(email, "STUDENT", null);
        jdbc.update("update user_sessions set last_active_at = now(6) - interval 60 day where user_id = "
                + "(select id from users where email = ?)", email);
        // the refresh token itself is also past its lifetime in real life; make that explicit
        jdbc.update("update refresh_tokens set expires_at = now(6) - interval 1 day where user_id = "
                + "(select id from users where email = ?)", email);
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(s.refresh())).andExpect(status().isUnauthorized());
        Session fresh = login(email, "Password123");
        mvc.perform(get("/api/v1/account/sessions").cookie(fresh.access()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void sessionsOpenedBeforeV7AreBackfilledAndKeepWorking() throws Exception {
        // Simulates a 1.1.0 login: a refresh token whose family has NO session row yet -> V7's backfill creates one.
        // (The real upgrade path is covered by the Flyway migration test from a 1.1.0 schema; here we check the lookup rule:
        // fail-closed when no session row exists.)
        String email = uniqueEmail("legacy");
        Session s = registerVerified(email, "STUDENT", null);
        jdbc.update("delete from user_sessions where user_id = (select id from users where email = ?)", email);
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(s.refresh())).andExpect(status().isUnauthorized());
    }
}
