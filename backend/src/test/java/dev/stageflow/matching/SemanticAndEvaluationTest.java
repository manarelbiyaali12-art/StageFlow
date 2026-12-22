package dev.stageflow.matching;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class SemanticAndEvaluationTest {

    @Test
    void percentileIsTheShareOfLessSimilarOffers() {
        double[] pool = {0.0, 0.1, 0.2, 0.3, 0.4};
        assertThat(SemanticAnalyzer.percentile(pool, 0.4, true)).isEqualTo(1.0);   // best of the pool
        assertThat(SemanticAnalyzer.percentile(pool, 0.2, true)).isEqualTo(0.5);   // 2 of the 4 others are below
        assertThat(SemanticAnalyzer.percentile(pool, 0.25, false)).isEqualTo(0.6); // outside the pool: 3 of 5
    }

    @Test
    void aucIsOneForAPerfectRankingAndHalfForNoSignal() {
        assertThat(MatchingEvaluationService.auc(List.of(90, 80), List.of(40, 30))).isEqualTo(1.0);
        assertThat(MatchingEvaluationService.auc(List.of(50, 50), List.of(50, 50))).isEqualTo(0.5);
        assertThat(MatchingEvaluationService.auc(List.of(30), List.of(90))).isZero();
    }

    @Test
    void noAucIsReportedWithoutEnoughRealDecisions() {
        List<int[]> rows = List.of(new int[] {90, 1}, new int[] {20, 0});
        MatchingEvaluationService.Evaluation e = MatchingEvaluationService.evaluate(rows);
        assertThat(e.status()).isEqualTo("INSUFFICIENT_DATA");
        assertThat(e.auc()).isNull();
        assertThat(e.caveats()).isNotEmpty();
    }

    @Test
    void reportsAucAndPerBandRatesWhenThereAreEnoughDecisions() {
        List<int[]> rows = new ArrayList<>();
        for (int i = 0; i < 25; i++) rows.add(new int[] {85, 1});
        for (int i = 0; i < 25; i++) rows.add(new int[] {30, 0});
        rows.add(new int[] {30, 1});
        MatchingEvaluationService.Evaluation e = MatchingEvaluationService.evaluate(rows);
        assertThat(e.status()).isEqualTo("OK");
        assertThat(e.auc()).isCloseTo(0.981, within(0.001));
        assertThat(e.byBand()).filteredOn(b -> b.band().equals("EXCELLENT")).first()
                .satisfies(b -> assertThat(b.positiveRate()).isEqualTo(100.0));
    }
}
