package dev.stageflow.config;

import dev.stageflow.security.SecurityProperties;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The prod profile must refuse to start with development settings (fail fast instead of running insecurely). */
class ProductionGuardTest {

    private static final String STRONG = "k7Qd0x8PZr2mT9vB4nY6cW1aE3sF5hJ8lU0oI2pR4tX6zV9b"; // 48 chars

    private static ProductionGuard guard(String secret, boolean secure, String baseUrl, boolean demo) {
        SecurityProperties sec = new SecurityProperties(secret, Duration.ofMinutes(15), Duration.ofDays(7), secure, List.of(baseUrl), false);
        return new ProductionGuard(sec, new AppProperties(baseUrl, null, true), demo, true);
    }

    @Test
    void acceptsAProductionConfiguration() {
        assertThatCode(() -> guard(STRONG, true, "https://stageflow.example.com", false).run(null)).doesNotThrowAnyException();
    }

    @Test
    void rejectsDisabledScannerEvenWhenProdProfileWasOverridden() {
        SecurityProperties sec = new SecurityProperties(STRONG, Duration.ofMinutes(15), Duration.ofDays(7), true, List.of("https://x.dev"), false);
        assertThatThrownBy(() -> new ProductionGuard(sec, new AppProperties("https://x.dev", null, false), false, false).run(null))
                .hasMessageContaining("antivirus");
    }

    @Test
    void rejectsTheDevelopmentSecret() {
        assertThatThrownBy(() -> guard("dev-only-secret-change-me-dev-only-secret-change-me-0123456789", true, "https://x.dev", false).run(null))
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void rejectsAShortSecret() {
        assertThatThrownBy(() -> guard("a".repeat(40), true, "https://x.dev", false).run(null)).hasMessageContaining("JWT_SECRET");
    }

    @Test
    void rejectsCookiesWithoutSecure() {
        assertThatThrownBy(() -> guard(STRONG, false, "https://x.dev", false).run(null)).hasMessageContaining("Secure");
    }

    @Test
    void rejectsDemoMode() {
        assertThatThrownBy(() -> guard(STRONG, true, "https://x.dev", true).run(null)).hasMessageContaining("DEMO_MODE");
    }

    @Test
    void rejectsAnHttpBaseUrlBecauseEmailLinksWouldBeWrong() {
        assertThatThrownBy(() -> guard(STRONG, true, "http://localhost:4200", false).run(null)).hasMessageContaining("APP_BASE_URL");
    }
}
