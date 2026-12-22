package dev.stageflow.ai;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Optional private service. No document, token or request body is logged. Failure never invents a score. */
@Component
public class NlpClient {
    public record Offer(Long id, String text) { }
    public record MatchRequest(String profile, List<Offer> offers) { }
    public record Match(Long id, Double score, List<String> shared, int profileConcepts, int offerConcepts) { }
    public record MatchResponse(String engine, List<Match> results) { }
    public record Document(String text, String language, int pages,
                           List<String> page_methods,
                           List<String> warnings) { }
    private final URI url;
    private final String token;
    private final boolean ocr;
    private final JsonMapper json = JsonMapper.builder().build();
    private final PrivateAiTransport transport = new PrivateAiTransport();
    private final Semaphore matchSlots = new Semaphore(2);
    private final Semaphore documentSlots = new Semaphore(1);

    public NlpClient(@Value("${stageflow.ai.url:}") String url,
                     @Value("${stageflow.ai.token:}") String token,
                     @Value("${stageflow.ai.ocr-enabled:false}") boolean ocr,
                     @Value("${stageflow.storage.scan-required:false}") boolean scanRequired) {
        this.url = url.isBlank() ? null : URI.create(url.replaceAll("/+$", ""));
        this.token = token;
        this.ocr = ocr;
        if (this.url != null && (!List.of("http", "https").contains(this.url.getScheme()) || this.url.getHost() == null
                || this.url.getUserInfo() != null || this.url.getQuery() != null || this.url.getFragment() != null || token.length() < 32))
            throw new IllegalArgumentException("Private AI URL and a separate 32-character token are required");
        if (ocr && (this.url == null || !scanRequired)) throw new IllegalArgumentException("OCR requires AI service and mandatory malware scan");
    }
    public boolean enabled() { return url != null; }
    public boolean ocrEnabled() { return ocr; }
    public Optional<MatchResponse> match(String profile, List<Offer> offers) {
        if (!enabled() || !matchSlots.tryAcquire()) return Optional.empty();
        try {
            return request("/v1/match", "application/json", json.writeValueAsBytes(new MatchRequest(profile, offers)), MatchResponse.class, 5);
        } catch (RuntimeException e) { return Optional.empty(); }
        finally { matchSlots.release(); }
    }
    public Optional<Document> extract(byte[] pdf) {
        if (!ocr || !documentSlots.tryAcquire()) return Optional.empty();
        try { return request("/v1/extract", "application/pdf", pdf, Document.class, 45); }
        finally { documentSlots.release(); }
    }
    private <T> Optional<T> request(String path, String type, byte[] data, Class<T> resultType, int timeout) {
        try {
            return transport.post(URI.create(url.toString() + path), token, type, data, timeout)
                    .flatMap(body -> {
                        try { return Optional.ofNullable(json.readValue(body, resultType)); }
                        catch (Exception e) { return Optional.empty(); }
                    });
        } catch (RuntimeException e) { return Optional.empty(); }
    }
}
