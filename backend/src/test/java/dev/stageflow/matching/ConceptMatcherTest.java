package dev.stageflow.matching;

import dev.stageflow.matching.text.ConceptMatcher;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class ConceptMatcherTest {
    @Test void recognizesMultilingualConceptsAndDeduplicates() {
        var match = ConceptMatcher.compare("تعلم الآلة، تحليل البيانات", "machine learning, data analysis, data analysis");
        assertThat(match.similarity()).isEqualTo(1.0);
        assertThat(match.shared()).containsExactly("Data analysis", "Machine learning");
    }
    @Test void abstainsWithInsufficientEvidence() {
        assertThat(ConceptMatcher.compare("Java", "Java SQL").similarity()).isNull();
    }
    @Test void excludesNegativeCandidateClausesButPreservesAffirmativeEvidence() {
        assertThat(ConceptMatcher.profileConcepts("I do not know Java or Python; learning them")).isEmpty();
        assertThat(ConceptMatcher.profileConcepts("Java SQL. No experience with Docker or Linux")).containsExactly("Java", "SQL");
        assertThat(ConceptMatcher.compare("essais textiles, solidité des couleurs", "Textile testing colorfastness").similarity()).isEqualTo(1.0);
    }
    @Test void doesNotTreatJavaAsJavaScript() {
        assertThat(ConceptMatcher.compare("Java SQL", "JavaScript Docker").similarity()).isZero();
    }
}
