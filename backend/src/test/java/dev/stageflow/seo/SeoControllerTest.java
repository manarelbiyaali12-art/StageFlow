package dev.stageflow.seo;
import dev.stageflow.config.AppProperties;
import dev.stageflow.internship.InternshipOfferRepository;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
class SeoControllerTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-11T12:00:00Z"), ZoneOffset.UTC);
    private final InternshipOfferRepository repo = mock(InternshipOfferRepository.class);
    private final AppProperties app = new AppProperties("https://example.com", null, true);
    @Test void demoNeverPublishesSitemap() {
        SeoController controller = new SeoController(repo, clock, app, true, true);
        assertThat(controller.robots().getBody()).contains("Disallow: /");
        assertThat(controller.index().getStatusCode().value()).isEqualTo(404);
        verifyNoInteractions(repo);
    }
    @Test void liveSitemapUsesDatabaseIds() {
        LocalDate today = LocalDate.now(clock);
        when(repo.countOpen(today)).thenReturn(2L);
        when(repo.findOpenIds(today, PageRequest.of(0, 5000))).thenReturn(List.of(42L, 99L));
        SeoController controller = new SeoController(repo, clock, app, true, false);
        assertThat(controller.index().getBody()).contains("/sitemap-offers-0.xml");
        assertThat(controller.offers(0).getBody()).contains("/internships/42", "/internships/99");
        assertThat(controller.offers(1).getStatusCode().value()).isEqualTo(404);
    }
}
