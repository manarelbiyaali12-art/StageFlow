package dev.stageflow.matching;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import dev.stageflow.matching.MatchResult.Criterion;
import dev.stageflow.matching.MatchResult.SemanticInsight;
import org.junit.jupiter.api.Test;

class HybridMatcherTest {

    private final MatchResult rules = new MatchResult(70, "GOOD", List.of(
            new Criterion("skills", "Skills", 55, 38.5, true, "3 of 4"),
            new Criterion("domain", "Field", 10, 10, true, ""),
            new Criterion("level", "Level", 10, 10, true, ""),
            new Criterion("location", "Location", 10, 5, false, ""),
            new Criterion("type", "Type", 10, 5, false, ""),
            new Criterion("availability", "Availability", 5, 1.5, false, "")),
            List.of("Java"), List.of("Docker"), List.of(), List.of("Build a project with Docker"));

    private static SemanticInsight insight(Integer pct, List<String> cvSkills) {
        return new SemanticInsight(pct, List.of("Spring Boot", "api"), cvSkills, List.of(), null);
    }

    @Test
    void weightsAreRules80PlusText20AndTheBreakdownSumsToTheScore() {
        MatchResult r = HybridMatcher.combine(rules, 0.9, insight(90, List.of()));
        assertThat(r.engine()).isEqualTo(MatchResult.HYBRID_V2);
        assertThat(r.criteria()).extracting(Criterion::weight).containsExactly(44, 8, 8, 8, 8, 4, 20);
        assertThat(r.criteria().stream().mapToInt(Criterion::weight).sum()).isEqualTo(100);
        double sum = r.criteria().stream().mapToDouble(Criterion::earned).sum();
        assertThat(r.score()).isEqualTo((int) Math.round(sum));
        assertThat(sum).isCloseTo(0.8 * 70 + 18, within(0.3));
        assertThat(r.criteria().getLast().detail()).contains("90%").contains("Spring Boot");
    }

    @Test
    void withoutEnoughTextTheRulesResultIsReturnedUnchanged() {
        MatchResult r = HybridMatcher.combine(rules, null, new SemanticInsight(null, List.of(), List.of(), List.of(), "NO_PROFILE_TEXT"));
        assertThat(r.engine()).isEqualTo(MatchResult.RULES_V1);
        assertThat(r.score()).isEqualTo(70);
        assertThat(r.criteria()).isEqualTo(rules.criteria());
        assertThat(r.semantic().note()).isEqualTo("NO_PROFILE_TEXT");
    }

    @Test
    void skillsFoundInTheCvAreSuggestedNeverCountedSilently() {
        MatchResult r = HybridMatcher.combine(rules, 0.5, insight(50, List.of("Docker", "Kubernetes")));
        assertThat(r.missingRequiredSkills()).containsExactly("Docker"); // still missing: the student has to declare it
        assertThat(r.suggestions()).anyMatch(s -> s.contains("Your CV mentions Docker, Kubernetes"));
    }

    @Test
    void textSimilarityCanMoveTheScoreByAtMostTwentyPoints() {
        int low = HybridMatcher.combine(rules, 0.0, insight(0, List.of())).score();
        int high = HybridMatcher.combine(rules, 1.0, insight(100, List.of())).score();
        assertThat(high - low).isEqualTo(20);
    }
}
