package dev.stageflow.it;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Broken-access-control regression tests (OWASP A01): roles, ownership, private offers, admin, actuator. */
class AccessControlIntegrationTest extends AbstractIntegrationTest {

    @Test
    void draftOffersOfOtherCompaniesStayPrivateEverywhere() throws Exception {
        Session recruiter = registerVerified(uniqueEmail("r"), "RECRUITER", "Secret Co");
        Session student = registerVerified(uniqueEmail("s"), "STUDENT", null);
        Long draft = createOffer(recruiter, "Confidential project", false);

        mvc.perform(get("/api/v1/internships/" + draft)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/internships/" + draft + "/similar")).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/me/favorites/" + draft).with(csrf()).cookie(student.access())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/me/matches/" + draft).cookie(student.access())).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/internships/" + draft + "/reports").with(csrf()).cookie(student.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"OTHER\",\"details\":\"x\"}")).andExpect(status().isNotFound());
    }

    @Test
    void conversationsAreLimitedToTheirParticipants() throws Exception {
        Session recruiter = registerVerified(uniqueEmail("r"), "RECRUITER", "Chat Co");
        Session student = registerVerified(uniqueEmail("s"), "STUDENT", null);
        Session stranger = registerVerified(uniqueEmail("x"), "STUDENT", null);
        Session otherRecruiter = registerVerified(uniqueEmail("r2"), "RECRUITER", "Nosy Co");
        Long offer = createOffer(recruiter, "Chat offer", true);
        Long app = idFrom(mvc.perform(post("/api/v1/internships/" + offer + "/applications").with(csrf()).cookie(student.access())
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());

        Long conv = idFrom(mvc.perform(post("/api/v1/applications/" + app + "/conversation").with(csrf()).cookie(student.access()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        mvc.perform(post("/api/v1/conversations/" + conv + "/messages").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"Hello!\"}")).andExpect(status().isCreated());
        mvc.perform(get("/api/v1/conversations/" + conv).cookie(student.access())).andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0].body").value("Hello!"));

        mvc.perform(get("/api/v1/conversations/" + conv).cookie(stranger.access())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/conversations/" + conv).cookie(otherRecruiter.access())).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/applications/" + app + "/conversation").with(csrf()).cookie(stranger.access())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/me/applications/" + app).cookie(stranger.access())).andExpect(status().isNotFound());
    }

    @Test
    void adminEndpointsRequireTheAdminRole() throws Exception {
        Session recruiter = registerVerified(uniqueEmail("r"), "RECRUITER", "NotAdmin Co");
        mvc.perform(get("/api/v1/admin/dashboard").cookie(recruiter.access())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/users").cookie(recruiter.access())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/dashboard")).andExpect(status().isUnauthorized());
    }

    @Test
    void suspendedAccountsLoseAccessImmediately() throws Exception {
        Session student = registerVerified(uniqueEmail("susp"), "STUDENT", null);
        mvc.perform(get("/api/v1/me/profile").cookie(student.access())).andExpect(status().isOk());
        jdbc.update("update users set status = 'SUSPENDED' where email = ?", student.email());
        // the JWT is still cryptographically valid, but the converter reloads the user on every request
        mvc.perform(get("/api/v1/me/profile").cookie(student.access())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(student.refresh())).andExpect(status().isUnauthorized());
    }

    @Test
    void actuatorIsNotReachableOnThePublicPortAndCsrfIsEnforced() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().is4xxClientError());
        mvc.perform(get("/actuator/prometheus")).andExpect(status().is4xxClientError());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"a@b.c\",\"password\":\"x\"}")).andExpect(status().isForbidden()); // no CSRF token
    }

    @Test
    void realtimeStreamRequiresAuthenticationAndStartsAsync() throws Exception {
        mvc.perform(get("/api/v1/stream")).andExpect(status().isUnauthorized());
        Session s = registerVerified(uniqueEmail("sse"), "STUDENT", null);
        mvc.perform(get("/api/v1/stream").cookie(s.access())).andExpect(request().asyncStarted());
    }
}
