package dev.stageflow.matching.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class TfIdfTest {

    private final TfIdf model = TfIdf.fit(List.of(
            List.of("java", "spring_boot", "api", "team"),
            List.of("react", "typescript", "ui", "team"),
            List.of("python", "pandas", "statistics", "team"),
            List.of("kubernetes", "docker", "linux", "team")));

    @Test
    void identicalDocumentsHaveSimilarityOneAndDisjointOnesZero() {
        Map<String, Double> v = model.vector(List.of("java", "api"));
        assertThat(TfIdf.cosine(v, v)).isCloseTo(1.0, within(1e-9));
        assertThat(TfIdf.cosine(v, model.vector(List.of("react", "ui")))).isZero();
        assertThat(TfIdf.cosine(v, model.vector(List.of()))).isZero();
    }

    @Test
    void rareTermsWeighMoreThanTermsEveryOfferUses() {
        Map<String, Double> student = model.vector(List.of("java", "team"));
        assertThat(student.get("java")).isGreaterThan(student.get("team"));
        double javaOffer = TfIdf.cosine(student, model.vector(List.of("java", "spring_boot", "api", "team")));
        double otherOffer = TfIdf.cosine(student, model.vector(List.of("react", "typescript", "ui", "team")));
        assertThat(javaOffer).isGreaterThan(otherOffer);
    }

    @Test
    void repetitionIsSublinear() {
        Map<String, Double> once = model.vector(List.of("java", "react"));
        Map<String, Double> tenTimes = model.vector(List.of("java", "java", "java", "java", "java", "java", "java", "java", "java", "java", "react"));
        // 10x "java" increases its share, but far less than 10x.
        assertThat(tenTimes.get("java") / tenTimes.get("react")).isLessThan(4).isGreaterThan(once.get("java") / once.get("react"));
    }

    @Test
    void sharedTermsExplainTheSimilarityBestFirst() {
        Map<String, Double> a = model.vector(List.of("java", "team", "docker"));
        Map<String, Double> b = model.vector(List.of("java", "team", "react"));
        assertThat(TfIdf.topSharedTerms(a, b, 5)).containsExactly("java", "team");
    }
}
