package dev.stageflow.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Recruiting teams: invitations, roles, removal, and strict isolation between companies. */
class TeamIntegrationTest extends AbstractIntegrationTest {

    private String invite(Session owner, String email, String role) throws Exception {
        mvc.perform(post("/api/v1/recruiter/team/invitations").with(csrf()).cookie(owner.access()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"role\":\"" + role + "\"}")).andExpect(status().isCreated());
        return lastToken(email, "invitations/accept");
    }

    @Test
    void invitedRecruiterJoinsTheCompanyAndSharesItsOffers() throws Exception {
        Session owner = registerVerified(uniqueEmail("owner"), "RECRUITER", "Team Co");
        Long offerId = createOffer(owner, "Team offer", true);
        String colleague = uniqueEmail("colleague");
        String token = invite(owner, colleague, "MEMBER");

        mvc.perform(get("/api/v1/invitations/preview").param("token", token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.companyName").value("Team Co")).andExpect(jsonPath("$.status").value("PENDING"));

        // registration with the invitation: joins the company, e-mail considered verified (the invite proved it)
        register(colleague, "RECRUITER", null, token);
        Session member = login(colleague, "Password123");
        mvc.perform(get("/api/v1/recruiter/offers/" + offerId).cookie(member.access())).andExpect(status().isOk());

        // MEMBER cannot manage the team nor edit the company profile
        mvc.perform(post("/api/v1/recruiter/team/invitations").with(csrf()).cookie(member.access()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + uniqueEmail("x") + "\",\"role\":\"MEMBER\"}")).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/recruiter/company").with(csrf()).cookie(member.access()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Hijacked\"}")).andExpect(status().isForbidden());

        // the invitation cannot be reused
        mvc.perform(get("/api/v1/invitations/preview").param("token", token)).andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void ownersOfAnotherCompanyCannotTouchThisTeamAndRemovalEndsSessions() throws Exception {
        Session owner = registerVerified(uniqueEmail("ownerA"), "RECRUITER", "Company A");
        Session intruder = registerVerified(uniqueEmail("ownerB"), "RECRUITER", "Company B");
        String colleague = uniqueEmail("memberA");
        register(colleague, "RECRUITER", null, invite(owner, colleague, "MEMBER"));
        Session member = login(colleague, "Password123");

        String team = mvc.perform(get("/api/v1/recruiter/team").cookie(owner.access())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Long memberId = jdbc.queryForObject("""
                select m.id from company_members m join users u on u.id = m.user_id where u.email = ?""", Long.class, colleague);
        assertThat(team).contains(colleague);

        mvc.perform(delete("/api/v1/recruiter/team/members/" + memberId).with(csrf()).cookie(intruder.access())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/recruiter/team/members/" + memberId).with(csrf()).cookie(owner.access())).andExpect(status().isNoContent());

        // removed member: refresh token revoked, no more company access
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(member.refresh())).andExpect(status().isUnauthorized());
        // The old JWT is invalid (401), not an authenticated user lacking a permission (403).
        mvc.perform(get("/api/v1/recruiter/offers").cookie(member.access())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/me").cookie(member.access())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/recruiter/team").cookie(member.access())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/recruiter/offers").cookie(owner.access())).andExpect(status().isOk());
        // Even after authenticating again, membership is gone. No company resources may be read.
        Session fresh = login(colleague, "Password123");
        mvc.perform(get("/api/v1/recruiter/offers").cookie(fresh.access())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/recruiter/team").cookie(fresh.access())).andExpect(status().isForbidden());
    }

    @Test
    void lastOwnerCannotBeDemotedAndInvitationsCanBeRevoked() throws Exception {
        Session owner = registerVerified(uniqueEmail("solo"), "RECRUITER", "Solo Co");
        Long ownerMemberId = jdbc.queryForObject("""
                select m.id from company_members m join users u on u.id = m.user_id where u.email = ?""", Long.class, owner.email());
        mvc.perform(patch("/api/v1/recruiter/team/members/" + ownerMemberId).with(csrf()).cookie(owner.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"MEMBER\"}"))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("last-owner"));

        String email = uniqueEmail("revoked");
        String token = invite(owner, email, "MEMBER");
        Long invId = jdbc.queryForObject("select id from company_invitations where email = ?", Long.class, email);
        mvc.perform(delete("/api/v1/recruiter/team/invitations/" + invId).with(csrf()).cookie(owner.access())).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"%s","password":"Password123","fullName":"Late","accountType":"RECRUITER","invitationToken":"%s"}""".formatted(email, token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invitationMustBeUsedWithTheInvitedAddress() throws Exception {
        Session owner = registerVerified(uniqueEmail("own"), "RECRUITER", "Mismatch Co");
        String token = invite(owner, uniqueEmail("invited"), "MEMBER");
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"%s","password":"Password123","fullName":"Other","accountType":"RECRUITER","invitationToken":"%s"}""".formatted(uniqueEmail("other"), token)))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("invitation-email-mismatch"));
    }
}
