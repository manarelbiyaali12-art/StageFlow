package dev.stageflow.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** E-mail verification, password reset and anti-enumeration behaviour (real DB, real security filters). */
class AuthFlowIntegrationTest extends AbstractIntegrationTest {

    @Test
    void registrationRequiresEmailVerificationBeforeLogin() throws Exception {
        String email = uniqueEmail("verify");
        register(email, "STUDENT", null, null);

        // Right password but unverified address -> 403 email-not-verified (revealed only after the correct password)
        mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"Password123\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("email-not-verified"));

        String token = lastToken(email, "verify-email");
        Session s = verify(token, email);
        assertThat(s.access()).isNotNull();
        assertThat(s.access().isHttpOnly()).isTrue();
        mvc.perform(get("/api/v1/auth/me").cookie(s.access())).andExpect(jsonPath("$.emailVerified").value(true));

        // single use
        mvc.perform(post("/api/v1/auth/verify-email").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\"}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid-or-expired-token"));
        login(email, "Password123");
    }

    @Test
    void expiredVerificationTokenIsRejected() throws Exception {
        String email = uniqueEmail("expired");
        register(email, "STUDENT", null, null);
        String token = lastToken(email, "verify-email");
        jdbc.update("update user_tokens t join users u on u.id = t.user_id set t.expires_at = now(6) - interval 1 minute where u.email = ?", email);
        mvc.perform(post("/api/v1/auth/verify-email").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void resendAndForgotPasswordDoNotRevealWhetherAnAccountExists() throws Exception {
        String known = uniqueEmail("known");
        registerVerified(known, "STUDENT", null);
        for (String path : new String[]{"/api/v1/auth/forgot-password", "/api/v1/auth/resend-verification"}) {
            String a = mvc.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + known + "\"}"))
                    .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
            String b = mvc.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"nobody-" + known + "\"}"))
                    .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
            assertThat(a).isEqualTo(b);
        }
    }

    @Test
    void passwordResetChangesPasswordAndRevokesExistingSessions() throws Exception {
        String email = uniqueEmail("reset");
        Session before = registerVerified(email, "STUDENT", null);

        mvc.perform(post("/api/v1/auth/forgot-password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\"}")).andExpect(status().isAccepted());
        String token = lastToken(email, "reset-password");

        mvc.perform(post("/api/v1/auth/reset-password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\",\"newPassword\":\"weak\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/auth/reset-password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\",\"newPassword\":\"BrandNewPass42\"}")).andExpect(status().isNoContent());

        // the refresh token of the old session no longer works
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(before.refresh())).andExpect(status().isUnauthorized());
        // old password refused, new password accepted
        mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"Password123\"}")).andExpect(status().isUnauthorized());
        login(email, "BrandNewPass42");
        // link is single-use
        mvc.perform(post("/api/v1/auth/reset-password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\",\"newPassword\":\"AnotherPass42\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void verificationEmailsAreRateLimited() throws Exception {
        String email = uniqueEmail("ratelimit");
        register(email, "STUDENT", null, null);
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/v1/auth/resend-verification").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"" + email + "\"}")).andExpect(status().isAccepted());
        }
        Integer queued = jdbc.queryForObject("select count(*) from email_outbox where recipient_email = ?", Integer.class, email);
        assertThat(queued).as("1 at registration, then the 60-second interval blocks immediate resends").isEqualTo(1);
    }

    @Test
    void repeatedFailedLoginsAreThrottledAcrossTheDatabase() throws Exception {
        String email = uniqueEmail("brute");
        registerVerified(email, "STUDENT", null);
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"" + email + "\",\"password\":\"WrongPass123\"}")).andExpect(status().isUnauthorized());
        }
        // even the right password is refused while blocked
        mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"Password123\"}")).andExpect(status().isTooManyRequests());
        Integer rows = jdbc.queryForObject("select count(*) from login_throttle", Integer.class);
        assertThat(rows).isPositive();
    }

    @Test
    void wrongPasswordIsRejectedWithoutRevealingWhetherEmailExists() throws Exception {
        String known = uniqueEmail("known2");
        registerVerified(known, "STUDENT", null);
        String a = mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + known + "\",\"password\":\"WrongPass123\"}")).andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String b = mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"x" + known + "\",\"password\":\"WrongPass123\"}")).andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        assertThat(a).isEqualTo(b);
    }
}
