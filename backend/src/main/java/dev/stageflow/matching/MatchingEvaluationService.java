package dev.stageflow.matching;

import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Honest, data-driven evaluation of the score recruiters see (rules-v1, stored on each application when it is submitted).
 *
 * Question: do candidates with a higher Smart Match score get shortlisted more often?
 * Positive = the application reached SHORTLISTED, INTERVIEW_SCHEDULED or ACCEPTED at least once.
 * Negative = it was REJECTED without ever reaching those stages. Undecided applications are ignored.
 * Metric: ROC AUC (probability that a random positive has a higher score than a random negative; 0.5 = no signal).
 *
 * Nothing is simulated: with fewer than {@value #MIN_PER_CLASS} positives or negatives the service answers
 * INSUFFICIENT_DATA and returns no AUC.
 */
@Service
public class MatchingEvaluationService {

    static final int MIN_PER_CLASS = 20;

    public record Bucket(String band, int decided, int positives, Double positiveRate) { }

    public record Evaluation(String status, int decided, int positives, int negatives, Double auc, List<Bucket> byBand,
                             String method, List<String> caveats) { }

    private final JdbcTemplate jdbc;

    public MatchingEvaluationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Evaluation evaluate() {
        List<int[]> rows = jdbc.query("""
                SELECT a.match_score,
                       MAX(CASE WHEN h.to_status IN ('SHORTLISTED', 'INTERVIEW_SCHEDULED', 'ACCEPTED') THEN 1 ELSE 0 END) AS positive,
                       MAX(CASE WHEN h.to_status = 'REJECTED' THEN 1 ELSE 0 END) AS rejected
                FROM applications a
                JOIN application_status_history h ON h.application_id = a.id
                GROUP BY a.id, a.match_score
                HAVING positive = 1 OR rejected = 1
                """, (rs, i) -> new int[] {rs.getInt(1), rs.getInt(2)});
        return evaluate(rows);
    }

    /** Pure part (unit-tested): rows of {score, positive(1/0)}. */
    static Evaluation evaluate(List<int[]> rows) {
        List<Integer> pos = new ArrayList<>(), neg = new ArrayList<>();
        for (int[] r : rows) (r[1] == 1 ? pos : neg).add(r[0]);
        List<Bucket> buckets = new ArrayList<>();
        for (String band : List.of("EXCELLENT", "GOOD", "FAIR", "LOW")) {
            int decided = 0, positives = 0;
            for (int[] r : rows) {
                if (MatchingEngine.band(r[0]).equals(band)) {
                    decided++;
                    positives += r[1];
                }
            }
            buckets.add(new Bucket(band, decided, positives, decided == 0 ? null : Math.round(1000.0 * positives / decided) / 10.0));
        }
        boolean enough = pos.size() >= MIN_PER_CLASS && neg.size() >= MIN_PER_CLASS;
        List<String> caveats = List.of(
                "Computed on the decisions stored in this database. Demo data is fictional: its numbers say nothing about the real world.",
                "Recruiters saw the score while deciding, so part of any correlation can come from the score influencing them (anchoring).",
                "Shortlisting reflects recruiters' judgement, which can itself be biased; a high AUC is not a proof of fairness.",
                "StageFlow collects no sensitive attribute (gender, age, nationality…), so group fairness cannot be measured from this data.");
        return new Evaluation(enough ? "OK" : "INSUFFICIENT_DATA", rows.size(), pos.size(), neg.size(),
                enough ? Math.round(auc(pos, neg) * 1000) / 1000.0 : null, buckets,
                "ROC AUC of the rules-v1 score stored at submission; positive = reached SHORTLISTED or beyond; negative = rejected before.",
                caveats);
    }

    /** Mann-Whitney formulation of the AUC; ties count half. O(P x N) is fine for thousands of decisions. */
    static double auc(List<Integer> pos, List<Integer> neg) {
        if (pos.isEmpty() || neg.isEmpty()) return Double.NaN;
        double wins = 0;
        for (int p : pos) {
            for (int n : neg) wins += p > n ? 1 : p == n ? 0.5 : 0;
        }
        return wins / ((double) pos.size() * neg.size());
    }
}
