package dev.stageflow.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/**
 * v1.2.0 server-side sessions: an access token is only as alive as its session ("sid" claim).
 * Runs against real MySQL and the real security filter chain.
 */
class SessionManagementIntegrationTest extends AbstractIntegrationTest {

    private void assertAccessTokenAccepted(Cookie access) throws Exception {
        mvc.perform(get("/api/v1/account/sessions").cookie(access)).andExpect(status().isOk());
    }

    private void assertAccessTokenRejected(Cookie access) throws Exception {
        mvc.perform(get("/api/v1/account/sessions").cookie(access)).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutKillsTheAccessTokenImmediately() throws Exception {
        Session s = registerVerified(uniqueEmail("logout-at"), "STUDENT", null);
        assertAccessTokenAccepted(s.access());
        mvc.perform(post("/api/v1/auth/logout").with(csrf()).cookie(s.refresh())).andExpect(status().isNoContent());
        assertAccessTokenRejected(s.access()); // v1.1.0: still valid until its 15 minutes were over
    }

    @Test
    void passwordResetKillsEveryAccessTokenOfTheUser() throws Exception {
        String email = uniqueEmail("reset-at");
        Session s = registerVerified(email, "STUDENT", null);
        mvc.perform(post("/api/v1/auth/forgot-password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\"}")).andExpect(status().isAccepted());
        String token = lastToken(email, "reset-password");
        mvc.perform(post("/api/v1/auth/reset-password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\",\"newPassword\":\"NewPassword456\"}")).andExpect(status().isNoContent());
        assertAccessTokenRejected(s.access());
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(s.refresh())).andExpect(status().isUnauthorized());
    }

    @Test
    void listShowsCurrentSessionFirstAndOnlyCoarseDeviceInfo() throws Exception {
        String email = uniqueEmail("list");
        Session first = registerVerified(email, "STUDENT", null);
        Session second = login(email, "Password123");
        String json = mvc.perform(get("/api/v1/account/sessions").cookie(second.access()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andReturn().getResponse().getContentAsString();
        assertThat(json).contains("\"current\":true").contains("\"current\":false");
        assertThat(json).doesNotContain("ipAddress").doesNotContain("userAgent");
        assertAccessTokenAccepted(first.access());
    }

    @Test
    void aUserCanRevokeAnotherDeviceButNotSomeoneElsesSession() throws Exception {
        String email = uniqueEmail("revoke-one");
        Session laptop = registerVerified(email, "STUDENT", null);
        Session phone = login(email, "Password123");
        Session stranger = registerVerified(uniqueEmail("stranger"), "STUDENT", null);

        String phoneSid = jdbc.queryForObject("""
                select s.id from user_sessions s join users u on u.id = s.user_id
                where u.email = ? order by s.created_at desc limit 1""", String.class, email);
        String strangerSid = jdbc.queryForObject("""
                select s.id from user_sessions s join users u on u.id = s.user_id where u.email = ?""", String.class, stranger.email());

        // IDOR: another user's session id is indistinguishable from an unknown one
        mvc.perform(delete("/api/v1/account/sessions/" + strangerSid).with(csrf()).cookie(laptop.access())).andExpect(status().isNotFound());
        assertAccessTokenAccepted(stranger.access());

        mvc.perform(delete("/api/v1/account/sessions/" + phoneSid).with(csrf()).cookie(laptop.access())).andExpect(status().isNoContent());
        assertAccessTokenRejected(phone.access());
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(phone.refresh())).andExpect(status().isUnauthorized());
        assertAccessTokenAccepted(laptop.access());
    }

    @Test
    void revokeOthersKeepsTheCurrentDeviceAndRevokeAllEndsEverything() throws Exception {
        String email = uniqueEmail("revoke-others");
        Session a = registerVerified(email, "STUDENT", null);
        Session b = login(email, "Password123");
        Session c = login(email, "Password123");

        mvc.perform(post("/api/v1/account/sessions/revoke-others").with(csrf()).cookie(b.access())).andExpect(status().isNoContent());
        assertAccessTokenRejected(a.access());
        assertAccessTokenRejected(c.access());
        assertAccessTokenAccepted(b.access());

        mvc.perform(post("/api/v1/account/sessions/revoke-all").with(csrf()).cookie(b.access())).andExpect(status().isNoContent());
        assertAccessTokenRejected(b.access());
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(b.refresh())).andExpect(status().isUnauthorized());
    }

    @Test
    void changePasswordRequiresTheCurrentPasswordAndEndsOtherSessionsOnly() throws Exception {
        String email = uniqueEmail("change-pw");
        Session laptop = registerVerified(email, "STUDENT", null);
        Session phone = login(email, "Password123");

        // wrong current password: 400 (NOT 401, which the SPA would read as "session expired")
        mvc.perform(post("/api/v1/account/change-password").with(csrf()).cookie(laptop.access())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"WrongPassword1\",\"newPassword\":\"NewPassword456\"}")).andExpect(status().isBadRequest());
        assertAccessTokenAccepted(phone.access());

        mvc.perform(post("/api/v1/account/change-password").with(csrf()).cookie(laptop.access())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"Password123\",\"newPassword\":\"NewPassword456\"}")).andExpect(status().isNoContent());
        assertAccessTokenAccepted(laptop.access());
        assertAccessTokenRejected(phone.access());
        login(email, "NewPassword456");
        mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"Password123\"}".formatted(email))).andExpect(status().isUnauthorized());
    }

    @Test
    void sessionEndpointsRequireAuthentication() throws Exception {
        mvc.perform(get("/api/v1/account/sessions")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/account/sessions/revoke-all").with(csrf())).andExpect(status().isUnauthorized());
    }

    @Test
    void replayInsideTheGraceWindowYieldsNoRefreshToken_andReplayAfterItRevokesTheSessionAndItsAccessToken() throws Exception {
        Session s = registerVerified(uniqueEmail("grace"), "STUDENT", null);
        MvcResult winner = mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(s.refresh())).andExpect(status().isOk()).andReturn();
        Cookie winnerRefresh = winner.getResponse().getCookie("sf_rt");
        assertThat(winnerRefresh).isNotNull();

        // same (now rotated) token again, immediately: benign race => access token only, no new refresh token
        MvcResult loser = mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(s.refresh())).andExpect(status().isOk()).andReturn();
        assertThat(loser.getResponse().getCookie("sf_at")).isNotNull();
        assertThat(loser.getResponse().getCookie("sf_rt")).isNull();

        // the winner's refresh cookie is still the only valid one and keeps working
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(winnerRefresh)).andExpect(status().isOk());

        // replay after the grace window: whole session revoked, including the access token of the loser
        jdbc.update("""
                update refresh_tokens t join users u on u.id = t.user_id
                set t.revoked_at = now(6) - interval 1 minute where u.email = ? and t.revoke_reason = 'ROTATED'""", s.email());
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(s.refresh())).andExpect(status().isUnauthorized());
        assertAccessTokenRejected(loser.getResponse().getCookie("sf_at"));
        Integer reuse = jdbc.queryForObject("select count(*) from user_sessions us join users u on u.id = us.user_id "
                + "where u.email = ? and us.revoke_reason = 'REUSE_DETECTED'", Integer.class, s.email());
        assertThat(reuse).isEqualTo(1);
    }
}
