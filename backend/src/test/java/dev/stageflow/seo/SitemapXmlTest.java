package dev.stageflow.seo;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
class SitemapXmlTest {
    @Test void configuredHttpsOriginOnly() {
        assertThat(SitemapXml.origin("https://stageflow.example.com/")).isEqualTo("https://stageflow.example.com");
        for (String bad : List.of("http://example.com", "https://user@example.com", "https://example.com/a", "https://example.com?q=1", "https://example.com#x")) {
            assertThatThrownBy(() -> SitemapXml.origin(bad)).isInstanceOf(IllegalArgumentException.class);
        }
    }
    @Test void escapesXmlAndRejectsExternalLinks() {
        assertThat(SitemapXml.render("https://example.com", List.of("/internships/3?q=a&b=2"), false)).contains("&amp;b=2", "<urlset", "</urlset>");
        assertThatThrownBy(() -> SitemapXml.render("https://example.com", List.of("//evil.example"), false)).isInstanceOf(IllegalArgumentException.class);
    }
}
