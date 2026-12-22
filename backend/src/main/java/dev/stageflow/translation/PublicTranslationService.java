package dev.stageflow.translation;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.Semaphore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/** Optional, local-only translation of explicitly selected public fields. Never modifies originals. */
@Service
public class PublicTranslationService {
    private static final Set<String> LANGUAGES = Set.of("en", "fr", "ar", "es");
    private record Key(String lang, Map<String, String> source) {}
    public record Result(String status, Map<String, String> fields) {}
    private final boolean enabled;
    private final RestClient client;
    private final Semaphore slots = new Semaphore(2);
    private volatile long retryAfter;
    private final Map<Key, Result> cache = Collections.synchronizedMap(new LinkedHashMap<>(256, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, Result> e) { return size() > 128; }
    });

    public PublicTranslationService(@Value("${stageflow.translation.enabled:false}") boolean enabled) {
        this.enabled = enabled;
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(35));
        // Fixed internal service name; no client-controlled host, URLs, API keys or redirects.
        client = RestClient.builder().requestFactory(factory).baseUrl("http://translator:5000").build();
    }
    public Result translate(String lang, Map<String, String> input) {
        if (!LANGUAGES.contains(lang)) return new Result("unsupported", Map.of());
        if (!enabled) return new Result("disabled", Map.of());
        var source = new LinkedHashMap<String, String>();
        input.forEach((k, v) -> { if (v != null && !v.isBlank()) source.put(k, v); });
        if (source.isEmpty()) return new Result("original", Map.of());
        if (source.size() > 7 || source.values().stream().anyMatch(v -> v.length() > 10000)
                || source.values().stream().mapToInt(String::length).sum() > 24000) return new Result("unavailable", Map.of());
        var key = new Key(lang, Map.copyOf(source));
        var previous = cache.get(key);
        if (previous != null) return previous;
        if ((retryAfter != 0 && System.nanoTime() - retryAfter < 0) || !slots.tryAcquire()) return new Result("unavailable", Map.of());
        try {
            // Batch API, plain text only. The application never renders the result as HTML.
            var response = client.post().uri("/translate").body(Map.of("q", new ArrayList<>(source.values()),
                    "source", "auto", "target", lang, "format", "text")).retrieve().body(Map.class);
            if (response == null || !(response.get("translatedText") instanceof List<?> texts) || texts.size() != source.size())
                return new Result("unavailable", Map.of());
            var fields = new LinkedHashMap<String, String>();
            int i = 0;
            for (String field : source.keySet()) {
                if (!(texts.get(i++) instanceof String value) || value.isBlank() || value.length() > 30000)
                    return new Result("unavailable", Map.of());
                fields.put(field, value);
            }
            var result = new Result("translated", Map.copyOf(fields));
            cache.put(key, result);
            return result;
        } catch (RuntimeException e) {
            retryAfter = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            return new Result("unavailable", Map.of());
        } finally { slots.release(); }
    }
}
