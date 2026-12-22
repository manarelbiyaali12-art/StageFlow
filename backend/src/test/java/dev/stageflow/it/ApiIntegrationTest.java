package dev.stageflow.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

/** End-to-end recruitment flow through the real API, security filters and MySQL. */
class ApiIntegrationTest extends AbstractIntegrationTest {

    @Test
    void endToEndRecruitmentFlowWithSecurityChecks() throws Exception {
        Session recruiter = registerVerified(uniqueEmail("rec"), "RECRUITER", "Acme Corp");
        Session otherRecruiter = registerVerified(uniqueEmail("rec2"), "RECRUITER", "Other Corp");
        Session student = registerVerified(uniqueEmail("stu"), "STUDENT", null);

        mvc.perform(get("/api/v1/internships")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/me/profile")).andExpect(status().isUnauthorized());

        mvc.perform(post("/api/v1/recruiter/offers").with(csrf()).cookie(student.access()).contentType(MediaType.APPLICATION_JSON).content(offerJson("X")))
                .andExpect(status().isForbidden());
        Long offerId = createOffer(recruiter, "Java Intern", false);

        // Draft offers are invisible publicly; applying is refused until published.
        mvc.perform(get("/api/v1/internships/" + offerId)).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/internships/" + offerId + "/applications").with(csrf()).cookie(student.access())
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnprocessableContent());

        // Another company's recruiter cannot touch this offer (404 = no information leak).
        mvc.perform(post("/api/v1/recruiter/offers/" + offerId + "/transition").with(csrf()).cookie(otherRecruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"target\":\"PUBLISHED\"}")).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/recruiter/offers/" + offerId + "/transition").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"target\":\"PUBLISHED\"}")).andExpect(status().isOk());

        // Resume upload: real PDF accepted, fake PDF refused (magic-byte check).
        mvc.perform(multipart("/api/v1/me/resumes").file(new MockMultipartFile("file", "cv.pdf", "application/pdf", "not a pdf".getBytes()))
                .with(csrf()).cookie(student.access())).andExpect(status().isBadRequest());
        String resumeJson = mvc.perform(multipart("/api/v1/me/resumes")
                .file(new MockMultipartFile("file", "cv.pdf", "application/pdf", ValidPdfFixture.onePage()))
                .with(csrf()).cookie(student.access())).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long resumeId = idFrom(resumeJson);

        String appBody = "{\"resumeId\":" + resumeId + ",\"coverLetter\":\"Hello\"}";
        String appJson = mvc.perform(post("/api/v1/internships/" + offerId + "/applications").with(csrf()).cookie(student.access())
                .contentType(MediaType.APPLICATION_JSON).content(appBody)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long applicationId = idFrom(appJson);
        mvc.perform(post("/api/v1/internships/" + offerId + "/applications").with(csrf()).cookie(student.access())
                .contentType(MediaType.APPLICATION_JSON).content(appBody)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("duplicate-application"));

        mvc.perform(patch("/api/v1/recruiter/applications/" + applicationId + "/status").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ACCEPTED\"}")).andExpect(status().isUnprocessableContent());
        mvc.perform(patch("/api/v1/recruiter/applications/" + applicationId + "/status").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SHORTLISTED\"}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHORTLISTED"));
        mvc.perform(get("/api/v1/recruiter/applications/" + applicationId).cookie(otherRecruiter.access())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/recruiter/applications/" + applicationId + "/resume").cookie(recruiter.access()))
                .andExpect(status().isOk()).andExpect(header().string("Content-Type", "application/pdf"));

        mvc.perform(get("/api/v1/me/applications/" + applicationId).cookie(student.access())).andExpect(status().isOk())
                .andExpect(jsonPath("$.history.length()").value(2))
                .andExpect(jsonPath("$.history[1].to").value("SHORTLISTED"));
        MvcResult unread = mvc.perform(get("/api/v1/notifications/unread-count").cookie(student.access())).andExpect(status().isOk()).andReturn();
        assertThat(unread.getResponse().getContentAsString()).contains("\"count\":1");

        // The status change also queued an e-mail (category APPLICATION_UPDATES) for the student.
        Integer mails = jdbc.queryForObject("select count(*) from email_outbox where recipient_email = ? and category = 'APPLICATION_UPDATES'",
                Integer.class, student.email());
        assertThat(mails).isEqualTo(1);

        mvc.perform(patch("/api/v1/recruiter/applications/" + applicationId + "/status").with(csrf()).cookie(student.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ACCEPTED\"}")).andExpect(status().isForbidden());
    }

    @Test
    void cannotSelfRegisterAsAdminAndValidationErrorsAreDetailed() throws Exception {
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"x@y.test\",\"password\":\"Password123\",\"fullName\":\"X\",\"accountType\":\"ADMIN\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"not-an-email\",\"password\":\"short\",\"fullName\":\"X Y\",\"accountType\":\"STUDENT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }
}
