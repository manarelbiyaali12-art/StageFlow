package dev.stageflow.matching;

import java.util.ArrayList;
import java.util.List;

import dev.stageflow.matching.MatchResult.Criterion;
import dev.stageflow.matching.MatchResult.SemanticInsight;

/**
 * Smart Match 2.0 = the UNCHANGED rules-v1 result, re-weighted to 80 points, plus a 20-point "text similarity" criterion.
 *
 * <pre>
 *   skills 55 -> 44   domain 10 -> 8   level 10 -> 8   location 10 -> 8   type 10 -> 8   availability 5 -> 4   text +20  = 100
 * </pre>
 * The breakdown still sums to the score (every point stays explainable). When the student's profile has too little text,
 * the rules-v1 result is returned as is (no hidden penalty) with a note explaining how to enable text similarity.
 * Pure function: no I/O, trivially unit-testable.
 */
public final class HybridMatcher {

    static final double RULES_SHARE = 0.8;
    static final int TEXT_WEIGHT = 20;

    private HybridMatcher() { }

    /** @param textRatio relative text similarity in [0,1] (percentile among open offers), or null if not computable */
    public static MatchResult combine(MatchResult rules, Double textRatio, SemanticInsight insight) {
        List<String> suggestions = new ArrayList<>(rules.suggestions());
        if (!insight.cvSkillsNotInProfile().isEmpty()) {
            List<String> first = insight.cvSkillsNotInProfile().subList(0, Math.min(3, insight.cvSkillsNotInProfile().size()));
            suggestions.add("Your CV mentions " + String.join(", ", first)
                    + ": add them to your profile skills (with your level) so Smart Match can count them.");
        }
        if (textRatio == null) {
            return new MatchResult(rules.score(), rules.band(), rules.criteria(), rules.matchedSkills(), rules.missingRequiredSkills(),
                    rules.missingNiceToHaveSkills(), suggestions, MatchResult.RULES_V1, insight);
        }
        List<Criterion> criteria = new ArrayList<>();
        for (Criterion c : rules.criteria()) {
            criteria.add(new Criterion(c.key(), c.label(), (int) Math.round(c.weight() * RULES_SHARE), round(c.earned() * RULES_SHARE),
                    c.satisfied(), c.detail()));
        }
        double ratio = Math.max(0, Math.min(1, textRatio));
        String detail = insight.sharedTerms().isEmpty()
                ? "Your profile and CV share almost no vocabulary with this offer."
                : "Closer to your profile than %d%% of open offers. Shared: %s.".formatted(
                        insight.similarityPercentile(), String.join(", ", insight.sharedTerms().subList(0, Math.min(5, insight.sharedTerms().size()))));
        criteria.add(new Criterion("text", "Profile & CV text similarity", TEXT_WEIGHT, round(TEXT_WEIGHT * ratio), ratio >= 0.6, detail));

        double total = criteria.stream().mapToDouble(Criterion::earned).sum();
        int score = (int) Math.round(Math.max(0, Math.min(100, total)));
        return new MatchResult(score, MatchingEngine.band(score), criteria, rules.matchedSkills(), rules.missingRequiredSkills(),
                rules.missingNiceToHaveSkills(), suggestions, MatchResult.HYBRID_V2, insight);
    }

    private static double round(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
