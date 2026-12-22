package dev.stageflow.translation;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class PublicTranslationServiceTest {
    @Test void disabledNeverPretendsTranslation() {
        var svc = new PublicTranslationService(false);
        assertThat(svc.translate("ar", Map.of("title", "Internship")).status()).isEqualTo("disabled");
        assertThat(svc.translate("ar", Map.of("title", "Internship")).fields()).isEmpty();
    }
    @Test void rejectsUnsupportedLocaleAndOversizedInputWithoutNetwork() {
        var svc = new PublicTranslationService(true);
        assertThat(svc.translate("http://example.test", Map.of("title", "Text")).status()).isEqualTo("unsupported");
        assertThat(svc.translate("es", Map.of("description", "x".repeat(10001))).status()).isEqualTo("unavailable");
        assertThat(svc.translate("es", Map.of("description", " ")).status()).isEqualTo("original");
    }
}
