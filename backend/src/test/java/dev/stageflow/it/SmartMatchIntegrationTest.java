package dev.stageflow.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalDate;
import java.util.List;

import com.jayway.jsonpath.JsonPath;
import dev.stageflow.demo.DemoPdfAccess;
import dev.stageflow.matching.OfferCorpus;
import dev.stageflow.matching.WeeklyDigestJob;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

/** Smart Match 2.0 through the real API: PDF text extraction, synonyms, hybrid score, recruiter isolation, evaluation. */
class SmartMatchIntegrationTest extends AbstractIntegrationTest {

    @Autowired OfferCorpus corpus;
    @Autowired WeeklyDigestJob digest;

    private Long offer(Session recruiter, String title, String description, String skillName) throws Exception {
        Long skillId = jdbc.queryForObject("select id from skills where name = ?", Long.class, skillName);
        String json = """
                {"title":"%s","summary":"%s","description":"%s","city":"Rabat","workMode":"HYBRID","type":"PFE","level":"ANY",
                 "durationMonths":6,"stipendMad":3000,"positions":1,"deadline":"%s","skills":[{"skillId":%d,"required":true}]}"""
                .formatted(title, title, description, LocalDate.now().plusDays(20), skillId);
        Long id = idFrom(mvc.perform(post("/api/v1/recruiter/offers").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        mvc.perform(post("/api/v1/recruiter/offers/" + id + "/transition").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"target\":\"PUBLISHED\"}")).andExpect(status().isOk());
        return id;
    }

    @Test
    void cvTextSynonymsAndHybridScoreWorkEndToEnd() throws Exception {
        Session recruiter = registerVerified(uniqueEmail("sm-rec"), "RECRUITER", "Cloudy Corp");
        Long devops = offer(recruiter, "DevOps Cloud Intern", "Deploy microservices on Kubernetes with Docker and Terraform, CI/CD pipelines on AWS, Linux servers.", "Docker");
        Long marketing = offer(recruiter, "Digital Marketing Intern", "Plan social media campaigns, write content, analyse audience engagement.", "Digital Marketing");
        offer(recruiter, "Data Analyst Intern", "Clean datasets with Pandas, statistics, dashboards in Power BI.", "Pandas");
        offer(recruiter, "Mobile Developer Intern", "Build a Flutter mobile application with offline mode.", "Flutter");
        offer(recruiter, "Product Designer Intern", "Design screens in Figma, run user research interviews, prototypes.", "Figma");

        Session student = registerVerified(uniqueEmail("sm-stu"), "STUDENT", null);
        // A CV that says "k8s" (not "Kubernetes"): the dictionary must still understand it.
        byte[] cv = DemoPdfAccess.demoPdf("Sam Student", "Cloud and infrastructure enthusiast", "ENSIAS", "Software engineering", "Rabat",
                List.of("k8s", "Docker", "Terraform", "AWS", "Linux", "Bash"));
        mvc.perform(multipart("/api/v1/me/resumes").file(new MockMultipartFile("file", "cv.pdf", "application/pdf", cv))
                        .with(csrf()).cookie(student.access()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.textStatus").value("EXTRACTED"));
        corpus.invalidate(); // offers were just published; other tests share this context

        String devopsMatch = mvc.perform(get("/api/v1/me/matches/" + devops).cookie(student.access()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.engine").value("hybrid-v2"))
                .andExpect(jsonPath("$.criteria[6].key").value("text"))
                .andExpect(jsonPath("$.criteria[6].weight").value(20))
                .andReturn().getResponse().getContentAsString();
        List<String> shared = JsonPath.read(devopsMatch, "$.semantic.sharedTerms");
        List<String> cvSkills = JsonPath.read(devopsMatch, "$.semantic.cvSkillsNotInProfile");
        int devopsPct = JsonPath.read(devopsMatch, "$.semantic.similarityPercentile");
        assertThat(shared).contains("Kubernetes");
        assertThat(cvSkills).contains("Kubernetes", "Docker", "Terraform"); // suggested, not silently counted
        assertThat(JsonPath.<List<String>>read(devopsMatch, "$.missingRequiredSkills")).contains("Docker");

        String marketingMatch = mvc.perform(get("/api/v1/me/matches/" + marketing).cookie(student.access()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int marketingPct = JsonPath.read(marketingMatch, "$.semantic.similarityPercentile");
        assertThat(devopsPct).isGreaterThan(marketingPct);
        double sum = JsonPath.<List<Double>>read(devopsMatch, "$.criteria[*].earned").stream().mapToDouble(Number::doubleValue).sum();
        assertThat((int) JsonPath.read(devopsMatch, "$.score")).isEqualTo((int) Math.round(sum));

        // Recruiters keep the transparent rules-v1 score (no CV-text influence on their side).
        String resumes = mvc.perform(get("/api/v1/me/resumes").cookie(student.access())).andReturn().getResponse().getContentAsString();
        Long resumeId = idFrom(resumes);
        Long appId = idFrom(mvc.perform(post("/api/v1/internships/" + devops + "/applications").with(csrf()).cookie(student.access())
                .contentType(MediaType.APPLICATION_JSON).content("{\"resumeId\":" + resumeId + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        mvc.perform(get("/api/v1/recruiter/applications/" + appId).cookie(recruiter.access()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liveMatch.engine").value("rules-v1"))
                .andExpect(jsonPath("$.liveMatch.criteria.length()").value(6));
    }

    @Test
    void recommendationsSkillGapAndWeeklyDigestUseTheSameEngine() throws Exception {
        Session recruiter = registerVerified(uniqueEmail("sm-reco-rec"), "RECRUITER", "Reco Corp");
        Long devops = offer(recruiter, "Platform Engineer Intern", "Kubernetes clusters, Docker images, Terraform and Linux automation.", "Kubernetes");
        Session student = registerVerified(uniqueEmail("sm-reco-stu"), "STUDENT", null);
        byte[] cv = DemoPdfAccess.demoPdf("Rae Student", "Infrastructure and automation", "EMI", "Computer engineering", "Rabat",
                List.of("Kubernetes", "Docker", "Terraform", "Linux"));
        mvc.perform(multipart("/api/v1/me/resumes").file(new MockMultipartFile("file", "cv.pdf", "application/pdf", cv))
                .with(csrf()).cookie(student.access())).andExpect(status().isCreated());
        corpus.invalidate();

        String recos = mvc.perform(get("/api/v1/me/recommendations?limit=20").cookie(student.access()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(recos, "$[*].offer.id");
        assertThat(ids).contains(devops.intValue());
        mvc.perform(get("/api/v1/me/skill-gap").cookie(student.access()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.offersAnalyzed").isNumber());

        // Opt in to the digest, run the job: one e-mail queued; running it again the same week queues nothing (dedup key).
        mvc.perform(put("/api/v1/notification-preferences").with(csrf()).cookie(student.access()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"emailApplicationUpdates\":true,\"emailInterviews\":true,\"emailMessages\":true,\"emailWeeklyDigest\":true}"))
                .andExpect(status().isOk());
        digest.sendDigests();
        digest.sendDigests();
        Integer digests = jdbc.queryForObject("select count(*) from email_outbox where recipient_email = ? and category = 'WEEKLY_DIGEST'",
                Integer.class, student.email());
        assertThat(digests).isEqualTo(1);
    }

    @Test
    void evaluationIsAdminOnlyAndNeverInventsNumbers() throws Exception {
        Session student = registerVerified(uniqueEmail("sm-eval-stu"), "STUDENT", null);
        mvc.perform(get("/api/v1/admin/matching/evaluation").cookie(student.access())).andExpect(status().isForbidden());

        String adminEmail = uniqueEmail("sm-admin");
        registerVerified(adminEmail, "STUDENT", null);
        jdbc.update("update users set role = 'ADMIN' where email = ?", adminEmail);
        Session admin = login(adminEmail, "Password123");
        mvc.perform(get("/api/v1/admin/matching/evaluation").cookie(admin.access()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INSUFFICIENT_DATA"))
                .andExpect(jsonPath("$.auc").doesNotExist())
                .andExpect(jsonPath("$.caveats.length()").value(4));
    }
}
