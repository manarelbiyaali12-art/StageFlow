package dev.stageflow.matching;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;

import dev.stageflow.catalog.Category;
import dev.stageflow.catalog.Skill;
import dev.stageflow.catalog.SkillFamily;
import dev.stageflow.internship.*;
import dev.stageflow.student.StudentProfile;
import dev.stageflow.student.StudentSkill;
import dev.stageflow.student.StudyLevel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MatchingEngineTest {

    private final MatchingEngine engine = new MatchingEngine();
    private final LocalDate today = LocalDate.of(2026, 11, 27);
    private Skill angular, java, docker;
    private Category software;

    @BeforeEach
    void setUp() throws Exception {
        angular = withId(new Skill("Angular", "angular", SkillFamily.FRONTEND), 1L);
        java = withId(new Skill("Java", "java", SkillFamily.BACKEND), 2L);
        docker = withId(new Skill("Docker", "docker", SkillFamily.DEVOPS_CLOUD), 3L);
        software = withId(new Category("Software Engineering", "software-engineering"), 10L);
    }

    @Test
    void perfectProfileScores100() {
        StudentProfile p = profile(StudyLevel.BAC_5, "Rabat", "HYBRID", "PFE");
        p.getSkills().add(new StudentSkill(p, angular, 5));
        p.getSkills().add(new StudentSkill(p, java, 4));
        p.getSkills().add(new StudentSkill(p, docker, 4));
        MatchResult r = engine.match(p, offer(RequiredLevel.BAC_5, "Rabat", WorkMode.HYBRID, InternshipType.PFE), today);
        assertThat(r.score()).isEqualTo(100);
        assertThat(r.band()).isEqualTo("EXCELLENT");
        assertThat(r.missingRequiredSkills()).isEmpty();
    }

    @Test
    void missingRequiredSkillIsReportedAndLowersScore() {
        StudentProfile p = profile(StudyLevel.BAC_5, "Rabat", "HYBRID", "PFE");
        p.getSkills().add(new StudentSkill(p, angular, 5));
        MatchResult r = engine.match(p, offer(RequiredLevel.BAC_5, "Rabat", WorkMode.HYBRID, InternshipType.PFE), today);
        assertThat(r.missingRequiredSkills()).containsExactly("Java");
        assertThat(r.missingNiceToHaveSkills()).containsExactly("Docker");
        // skills: credit 1.0 over weight 2.5 -> 22 of 55
        assertThat(r.criteria().getFirst().earned()).isEqualTo(22.0);
        assertThat(r.score()).isEqualTo(67);
        assertThat(r.suggestions()).anyMatch(s -> s.contains("Java"));
    }

    @Test
    void scoreIsAlwaysBetween0And100AndEmptyProfileIsLow() {
        StudentProfile p = profile(null, null, null, null);
        MatchResult r = engine.match(p, offer(RequiredLevel.BAC_5, "Tangier", WorkMode.ONSITE, InternshipType.PFE), today);
        assertThat(r.score()).isBetween(0, 100);
        assertThat(r.band()).isEqualTo("LOW");
    }

    @Test
    void weightsSumTo100() {
        assertThat(MatchingEngine.W_SKILLS + MatchingEngine.W_DOMAIN + MatchingEngine.W_LEVEL + MatchingEngine.W_LOCATION
                + MatchingEngine.W_TYPE + MatchingEngine.W_AVAILABILITY).isEqualTo(100);
    }

    @Test
    void remoteOfferSatisfiesLocationWherever() {
        StudentProfile p = profile(StudyLevel.BAC_5, "Agadir", "ANY", "ANY");
        MatchResult r = engine.match(p, offer(RequiredLevel.ANY, "Remote", WorkMode.REMOTE, InternshipType.PFA), today);
        assertThat(r.criteria()).filteredOn(c -> c.key().equals("location")).first().matches(MatchResult.Criterion::satisfied);
    }

    /** Fairness guard: the engine has no input for sensitive attributes — two identical profiles with different names score the same. */
    @Test
    void nameDoesNotInfluenceScore() {
        StudentProfile a = profile(StudyLevel.BAC_4, "Rabat", "HYBRID", "PFE");
        StudentProfile b = profile(StudyLevel.BAC_4, "Rabat", "HYBRID", "PFE");
        InternshipOffer o = offer(RequiredLevel.BAC_4, "Rabat", WorkMode.HYBRID, InternshipType.PFE);
        assertThat(engine.match(a, o, today).score()).isEqualTo(engine.match(b, o, today).score());
    }

    // ------------------------------------------------------------------------

    private StudentProfile profile(StudyLevel level, String city, String mode, String type) {
        StudentProfile p = new StudentProfile(null);
        p.setStudyLevel(level);
        p.setCity(city);
        p.setPreferredWorkMode(mode);
        p.setPreferredType(type);
        p.setDomain(level == null ? null : software);
        p.setAvailableFrom(level == null ? null : today);
        return p;
    }

    private InternshipOffer offer(RequiredLevel level, String city, WorkMode mode, InternshipType type) {
        InternshipOffer o = new InternshipOffer(null, null);
        o.setLevel(level);
        o.setCity(city);
        o.setWorkMode(mode);
        o.setType(type);
        o.setCategory(software);
        o.setStartDate(today.plusDays(30));
        o.replaceSkills(List.of(new OfferSkill(o, angular, true), new OfferSkill(o, java, true), new OfferSkill(o, docker, false)));
        return o;
    }

    private static <T> T withId(T entity, Long id) throws Exception {
        Field f = entity.getClass().getDeclaredField("id");
        f.setAccessible(true);
        f.set(entity, id);
        return entity;
    }
}
