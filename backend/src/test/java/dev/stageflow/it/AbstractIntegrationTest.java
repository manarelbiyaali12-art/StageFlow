package dev.stageflow.it;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.servlet.http.Cookie;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Base class for integration tests: real Spring context + ONE real MySQL 8.4 (Testcontainers) shared by every
 * test class (singleton container => the Spring context is cached and reused, the suite stays fast).
 * Each test uses unique e-mails, so tests never depend on each other's data.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "stageflow.storage.root=target/test-uploads",
        "stageflow.demo.enabled=false",
        "stageflow.app.mail-dispatch-enabled=false",   // e-mails stay in the outbox table, where tests read them
        "management.server.port=0"
})
public abstract class AbstractIntegrationTest {

    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

    static {
        MYSQL.start();
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected JdbcTemplate jdbc;

    protected record Session(Cookie access, Cookie refresh, String email) {
        Cookie[] cookies() { return new Cookie[]{access, refresh}; }
    }

    protected static String uniqueEmail(String prefix) {
        return prefix.toLowerCase(java.util.Locale.ROOT) + "-" + UUID.randomUUID().toString().substring(0, 8) + "@test.stageflow.dev";
    }

    /** Registers, reads the verification link from the outbox, verifies, and returns the session cookies. */
    protected Session registerVerified(String email, String type, String company) throws Exception {
        register(email, type, company, null);
        return verify(lastToken(email, "verify-email"), email);
    }

    protected void register(String email, String type, String company, String invitationToken) throws Exception {
        String body = """
                {"email":"%s","password":"Password123","fullName":"Test %s","accountType":"%s"%s%s}"""
                .formatted(email, type.toLowerCase(), type, company == null ? "" : ",\"companyName\":\"" + company + "\"",
                        invitationToken == null ? "" : ",\"invitationToken\":\"" + invitationToken + "\"");
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
    }

    protected Session verify(String token, String email) throws Exception {
        MvcResult r = mvc.perform(post("/api/v1/auth/verify-email").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\"}")).andExpect(status().isOk()).andReturn();
        return new Session(r.getResponse().getCookie("sf_at"), r.getResponse().getCookie("sf_rt"), email);
    }

    protected Session login(String email, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password))).andExpect(status().isOk()).andReturn();
        return new Session(r.getResponse().getCookie("sf_at"), r.getResponse().getCookie("sf_rt"), email);
    }

    /** Extracts the raw token from the latest e-mail sent to this address (link path e.g. "verify-email"). */
    protected String lastToken(String email, String path) {
        String text = jdbc.queryForObject("select body_text from email_outbox where recipient_email = ? order by id desc limit 1",
                String.class, email);
        Matcher m = Pattern.compile(path + "\\?token=([A-Za-z0-9_-]+)").matcher(text);
        if (!m.find()) throw new AssertionError("No " + path + " link in: " + text);
        return m.group(1);
    }

    protected static String offerJson(String title) {
        return """
                {"title":"%s","summary":"Build APIs","description":"Long description","city":"Rabat",
                 "workMode":"HYBRID","type":"PFE","level":"ANY","durationMonths":6,"stipendMad":3000,"positions":1,
                 "deadline":"%s","skills":[{"skillId":1,"required":true}]}""".formatted(title, LocalDate.now().plusDays(20));
    }

    protected Long createOffer(Session recruiter, String title, boolean publish) throws Exception {
        String json = mvc.perform(post("/api/v1/recruiter/offers").with(csrf()).cookie(recruiter.access())
                .contentType(MediaType.APPLICATION_JSON).content(offerJson(title))).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long id = idFrom(json);
        if (publish) {
            mvc.perform(post("/api/v1/recruiter/offers/" + id + "/transition").with(csrf()).cookie(recruiter.access())
                    .contentType(MediaType.APPLICATION_JSON).content("{\"target\":\"PUBLISHED\"}")).andExpect(status().isOk());
        }
        return id;
    }

    protected static Long idFrom(String json) {
        Matcher m = Pattern.compile("\"id\":(\\d+)").matcher(json);
        if (!m.find()) throw new AssertionError("no id in " + json);
        return Long.valueOf(m.group(1));
    }
}
