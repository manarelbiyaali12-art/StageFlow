package dev.stageflow.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;

/**
 * Concurrency of refresh-token rotation against real MySQL row locks.
 * v1.0 used read-then-revoke: parallel refreshes with the same token could all "win", or a legitimate
 * second tab could be treated as an attacker and log the user out.
 */
class RefreshTokenConcurrencyIntegrationTest extends AbstractIntegrationTest {

    @Test
    void parallelRefreshesWithTheSameTokenAreAllServedWithoutRevokingTheSession() throws Exception {
        Session s = registerVerified(uniqueEmail("race"), "STUDENT", null);
        int threads = 8;
        AtomicInteger refreshCookiesIssued = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Callable<Integer> call = () -> {
                start.await();
                var response = mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(s.refresh())).andReturn().getResponse();
                if (response.getCookie("sf_rt") != null) refreshCookiesIssued.incrementAndGet();
                return response.getStatus();
            };
            results.add(pool.submit(call));
        }
        start.countDown();
        for (Future<Integer> f : results) assertThat(f.get()).isEqualTo(200);
        pool.shutdown();
        assertThat(refreshCookiesIssued.get()).as("only the winner may receive a new refresh token").isEqualTo(1);

        // exactly one request rotated the original token; the others were served inside the grace window
        Integer rotated = jdbc.queryForObject("""
                select count(*) from refresh_tokens t join users u on u.id = t.user_id
                where u.email = ? and t.revoke_reason = 'ROTATED'""", Integer.class, s.email());
        assertThat(rotated).isEqualTo(1);
        Integer reuse = jdbc.queryForObject("""
                select count(*) from refresh_tokens t join users u on u.id = t.user_id
                where u.email = ? and t.revoke_reason = 'REUSE_DETECTED'""", Integer.class, s.email());
        assertThat(reuse).isZero();
    }

    @Test
    void replayingARotatedTokenAfterTheGraceWindowRevokesTheWholeFamily() throws Exception {
        Session s = registerVerified(uniqueEmail("replay"), "STUDENT", null);
        var first = mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(s.refresh())).andExpect(status().isOk()).andReturn();
        Cookie newRefresh = first.getResponse().getCookie("sf_rt");

        // simulate an attacker replaying the stolen OLD token one minute later
        jdbc.update("""
                update refresh_tokens t join users u on u.id = t.user_id
                set t.revoked_at = now(6) - interval 1 minute where u.email = ? and t.revoke_reason = 'ROTATED'""", s.email());
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(s.refresh())).andExpect(status().isUnauthorized());

        // ...and the legitimate user's newer token died with the family
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(newRefresh)).andExpect(status().isUnauthorized());
        Integer audit = jdbc.queryForObject("select count(*) from audit_logs where action = 'REFRESH_TOKEN_REUSE_DETECTED'", Integer.class);
        assertThat(audit).isPositive();
    }

    @Test
    void logoutRevokesTheFamily() throws Exception {
        Session s = registerVerified(uniqueEmail("logout"), "STUDENT", null);
        mvc.perform(post("/api/v1/auth/logout").with(csrf()).cookie(s.refresh())).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(s.refresh())).andExpect(status().isUnauthorized());
    }
}
