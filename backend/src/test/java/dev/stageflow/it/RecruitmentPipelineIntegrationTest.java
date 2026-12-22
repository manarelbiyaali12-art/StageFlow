package dev.stageflow.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

/** Recruiter pipeline: board, private notes, interview scheduling rules, terminal states and company isolation. */
class RecruitmentPipelineIntegrationTest extends AbstractIntegrationTest {

    private Session recruiter;
    private Session otherRecruiter;
    private Session student;
    private Long offerId;
    private Long applicationId;

    @BeforeEach
    void apply() throws Exception {
        recruiter = registerVerified(uniqueEmail("pipe-rec"), "RECRUITER", "Pipeline Corp");
        otherRecruiter = registerVerified(uniqueEmail("pipe-other"), "RECRUITER", "Elsewhere Inc");
        student = registerVerified(uniqueEmail("pipe-stu"), "STUDENT", null);
        offerId = createOffer(recruiter, "Data Intern", true);
        String resume = mvc.perform(multipart("/api/v1/me/resumes")
                        .file(new MockMultipartFile("file", "cv.pdf", "application/pdf", ValidPdfFixture.onePage()))
                        .with(csrf()).cookie(student.access()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String app = mvc.perform(post("/api/v1/internships/" + offerId + "/applications").with(csrf()).cookie(student.access())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"resumeId\":" + idFrom(resume) + ",\"coverLetter\":\"Hi\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        applicationId = idFrom(app);
    }

    private org.springframework.test.web.servlet.ResultActions move(Session who, String target) throws Exception {
        return mvc.perform(patch("/api/v1/recruiter/applications/" + applicationId + "/status").with(csrf()).cookie(who.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + target + "\"}"));
    }

    @Test
    void boardShowsTheCandidateAndIsInvisibleToOtherCompanies() throws Exception {
        mvc.perform(get("/api/v1/recruiter/offers/" + offerId + "/pipeline").cookie(recruiter.access()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cards.length()").value(1))
                .andExpect(jsonPath("$.cards[0].status").value("SUBMITTED"));
        mvc.perform(get("/api/v1/recruiter/offers/" + offerId + "/pipeline").cookie(otherRecruiter.access())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/recruiter/offers/" + offerId + "/pipeline").cookie(student.access())).andExpect(status().isForbidden());
    }

    @Test
    void privateNotesAreVisibleToTheCompanyOnlyAndNeverToTheStudent() throws Exception {
        mvc.perform(post("/api/v1/recruiter/applications/" + applicationId + "/notes").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"  Strong SQL skills  \"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.body").value("Strong SQL skills"));
        mvc.perform(post("/api/v1/recruiter/applications/" + applicationId + "/notes").with(csrf()).cookie(otherRecruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"x\"}")).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/recruiter/applications/" + applicationId + "/notes").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"\"}")).andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/recruiter/applications/" + applicationId).cookie(recruiter.access()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.notes.length()").value(1));
        String studentView = mvc.perform(get("/api/v1/me/applications/" + applicationId).cookie(student.access()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(studentView).doesNotContain("Strong SQL skills");
    }

    @Test
    void interviewStageCanOnlyBeReachedBySchedulingAnInterview() throws Exception {
        move(recruiter, "UNDER_REVIEW").andExpect(status().isOk());
        move(recruiter, "INTERVIEW_SCHEDULED").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("use-interview-scheduling"));

        String when = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS).toString();
        String body = "{\"scheduledAt\":\"" + when + "\",\"durationMinutes\":45,\"mode\":\"ONLINE\",\"meetingUrl\":\"https://meet.example.test/abc\","
                + "\"internalNotes\":\"ask about the thesis\"}";
        mvc.perform(post("/api/v1/recruiter/applications/" + applicationId + "/interviews").with(csrf()).cookie(otherRecruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/recruiter/applications/" + applicationId + "/interviews").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content(body.replace("https://", "http://"))).andExpect(status().isBadRequest());
        // Business rule: only a shortlisted candidate can be invited.
        mvc.perform(post("/api/v1/recruiter/applications/" + applicationId + "/interviews").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("not-shortlisted"));
        move(recruiter, "SHORTLISTED").andExpect(status().isOk());
        mvc.perform(post("/api/v1/recruiter/applications/" + applicationId + "/interviews").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());

        mvc.perform(get("/api/v1/me/applications/" + applicationId).cookie(student.access()))
                .andExpect(jsonPath("$.summary.status").value("INTERVIEW_SCHEDULED"));
        // Internal notes are for the company: the student's interview list must not expose them.
        String interviews = mvc.perform(get("/api/v1/me/interviews").cookie(student.access()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(interviews).contains("meet.example.test").doesNotContain("ask about the thesis");
    }

    @Test
    void aWithdrawnApplicationIsTerminal() throws Exception {
        mvc.perform(post("/api/v1/me/applications/" + applicationId + "/withdraw").with(csrf()).cookie(student.access()))
                .andExpect(status().isOk());
        move(recruiter, "UNDER_REVIEW").andExpect(status().isUnprocessableContent());
        Integer history = jdbc.queryForObject("select count(*) from application_status_history where application_id = ?", Integer.class, applicationId);
        assertThat(history).isEqualTo(2); // SUBMITTED, WITHDRAWN — the refused move left no trace
    }
}
