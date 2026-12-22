package dev.stageflow.seo;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import dev.stageflow.config.AppProperties;
import dev.stageflow.internship.InternshipOfferRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import java.util.concurrent.TimeUnit;

@RestController
public class SeoController {
    private static final int PAGE_SIZE = 5000;
    private final InternshipOfferRepository offers;
    private final Clock clock;
    private final String origin;
    private final boolean indexing;
    public SeoController(InternshipOfferRepository offers, Clock clock, AppProperties app,
            @Value("${stageflow.seo.indexing-enabled:false}") boolean enabled,
            @Value("${stageflow.demo.enabled:false}") boolean demo) {
        this.offers = offers;
        this.clock = clock;
        this.indexing = enabled && !demo;
        this.origin = indexing ? SitemapXml.origin(app.baseUrl()) : "";
    }
    @GetMapping(value="/robots.txt", produces="text/plain")
    public ResponseEntity<String> robots() {
        String body = indexing ? "User-agent: *\nDisallow: /api/\nDisallow: /student\nDisallow: /recruiter\nDisallow: /admin\nDisallow: /settings\nDisallow: /login\nDisallow: /register\nDisallow: /verify-email\nDisallow: /reset-password\nDisallow: /invitations/\nSitemap: " + origin + "/sitemap.xml\n" : "User-agent: *\nDisallow: /\n";
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(5, TimeUnit.MINUTES)).body(body);
    }
    @GetMapping(value="/sitemap.xml", produces="application/xml")
    public ResponseEntity<String> index() {
        if (!indexing) return ResponseEntity.notFound().build();
        long pages = (offers.countOpen(LocalDate.now(clock)) + PAGE_SIZE - 1) / PAGE_SIZE;
        if (pages > 49999) return ResponseEntity.status(503).build();
        List<String> paths = new ArrayList<>();
        paths.add("/sitemap-pages.xml");
        for (long i = 0; i < pages; i++) paths.add("/sitemap-offers-" + i + ".xml");
        return xml(SitemapXml.render(origin, paths, true));
    }
    @GetMapping(value="/sitemap-pages.xml", produces="application/xml")
    public ResponseEntity<String> pages() {
        if (!indexing) return ResponseEntity.notFound().build();
        return xml(SitemapXml.render(origin, List.of("/", "/internships", "/companies", "/how-it-works", "/privacy", "/terms"), false));
    }
    @GetMapping(value="/sitemap-offers-{page}.xml", produces="application/xml")
    public ResponseEntity<String> offers(@PathVariable int page) {
        if (!indexing || page < 0 || page >= 49999) return ResponseEntity.notFound().build();
        LocalDate today = LocalDate.now(clock);
        if ((long) page * PAGE_SIZE >= offers.countOpen(today)) return ResponseEntity.notFound().build();
        List<String> paths = offers.findOpenIds(today, PageRequest.of(page, PAGE_SIZE)).stream().map(id -> "/internships/" + id).toList();
        return xml(SitemapXml.render(origin, paths, false));
    }
    private ResponseEntity<String> xml(String value) {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(5, TimeUnit.MINUTES)).body(value);
    }
}
