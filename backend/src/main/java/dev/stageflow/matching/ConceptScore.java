package dev.stageflow.matching;

import java.util.*;
import dev.stageflow.matching.MatchResult.Criterion;
import dev.stageflow.matching.MatchResult.SemanticInsight;
import dev.stageflow.matching.text.ConceptMatcher;

/** A student-only score. Absolute concept overlap, not a probability or a percentile. */
public final class ConceptScore {
    private ConceptScore() {}
    public static MatchResult combine(MatchResult rules, ConceptMatcher.Result result) {
        return combine(rules, result, MatchResult.CONCEPTS_V3);
    }
    public static MatchResult unavailable(MatchResult rules) {
        return new MatchResult(rules.score(), rules.band(), rules.criteria(), rules.matchedSkills(), rules.missingRequiredSkills(),
                rules.missingNiceToHaveSkills(), rules.suggestions(), MatchResult.RULES_V1,
                new SemanticInsight(null, List.of(), List.of(), List.of(), "AI_UNAVAILABLE"));
    }
    public static MatchResult combine(MatchResult rules, ConceptMatcher.Result result, String engine) {
        var insight = new SemanticInsight(null, result.shared(), List.of(), List.of(),
                result.similarity() == null ? "INSUFFICIENT_CONCEPTS" : null);
        if (result.similarity() == null) {
            return new MatchResult(rules.score(), rules.band(), rules.criteria(), rules.matchedSkills(), rules.missingRequiredSkills(),
                    rules.missingNiceToHaveSkills(), rules.suggestions(), MatchResult.RULES_V1, insight);
        }
        List<Criterion> criteria = new ArrayList<>();
        for (Criterion c : rules.criteria()) {
            criteria.add(new Criterion(c.key(), c.label(), (int)Math.round(c.weight()*0.8), round(c.earned()*0.8), c.satisfied(), c.detail()));
        }
        double similarity = result.similarity();
        criteria.add(new Criterion("concepts", "Multilingual concept similarity", 20, round(20*similarity), similarity >= 0.6,
                "%d shared technical concepts; absolute similarity %.0f%%. Mentions are not verified skills.".formatted(result.shared().size(), similarity*100)));
        int score = (int)Math.round(criteria.stream().mapToDouble(Criterion::earned).sum());
        return new MatchResult(score, MatchResult.bandFor(score), List.copyOf(criteria), rules.matchedSkills(), rules.missingRequiredSkills(),
                rules.missingNiceToHaveSkills(), rules.suggestions(), engine, insight);
    }
    private static double round(double x) { return Math.round(x*10)/10.0; }
}
