package dev.stageflow.matching;

import java.util.List;

/**
 * Explainable result of Smart Match. Every point of the score can be traced to a criterion.
 * It never rejects anyone automatically: it is an aid for humans.
 *
 * @param engine   "rules-v1" (transparent weighted rules only) or "hybrid-v2" (rules 80 % + text similarity 20 %)
 * @param semantic text-analysis insights (null for rules-v1 results computed without text analysis)
 */
public record MatchResult(int score, String band, List<Criterion> criteria, List<String> matchedSkills,
                          List<String> missingRequiredSkills, List<String> missingNiceToHaveSkills, List<String> suggestions,
                          String engine, SemanticInsight semantic) {

    public static final String RULES_V1 = "rules-v1";
    public static final String HYBRID_V2 = "hybrid-v2";
    public static final String PYTHON_CONCEPTS_V1 = "python-concepts-v1";
    public static final String CONCEPTS_V3 = "concepts-v3";

    static String bandFor(int score) {
        if (score >= 80) return "EXCELLENT";
        if (score >= 60) return "GOOD";
        if (score >= 40) return "FAIR";
        return "LOW";
    }

    /** v1 constructor (deterministic rules only): unchanged callers keep compiling and keep the same output. */
    public MatchResult(int score, String band, List<Criterion> criteria, List<String> matchedSkills,
                       List<String> missingRequiredSkills, List<String> missingNiceToHaveSkills, List<String> suggestions) {
        this(score, band, criteria, matchedSkills, missingRequiredSkills, missingNiceToHaveSkills, suggestions, RULES_V1, null);
    }

    public record Criterion(String key, String label, int weight, double earned, boolean satisfied, String detail) { }

    /**
     * @param similarityPercentile share of open offers whose text is LESS similar to the student's profile than this one (0-100);
     *                             null when the profile has too little text to compare
     * @param sharedTerms          terms that contribute most to the similarity (the explanation)
     * @param cvSkillsNotInProfile catalog skills found in the CV / bio but not declared in the profile (never counted silently)
     * @param offerTextSkills      catalog skills mentioned in the offer text but not tagged as required/nice-to-have
     * @param note                 why text similarity was not used (NO_PROFILE_TEXT, SMALL_CORPUS), null when it was
     */
    public record SemanticInsight(Integer similarityPercentile, List<String> sharedTerms, List<String> cvSkillsNotInProfile,
                                  List<String> offerTextSkills, String note) { }
}
