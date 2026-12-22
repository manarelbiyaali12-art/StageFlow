package dev.stageflow.ai;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Shared authenticated transport: no redirects, bounded response bytes and whole-response deadline. */
public final class PrivateAiTransport {
    private static final int MAX_RESPONSE = 2_000_000;
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(2)).followRedirects(HttpClient.Redirect.NEVER).build();

    public Optional<byte[]> post(URI endpoint, String token, String type, byte[] data, int seconds) {
        if (data == null || data.length == 0 || data.length > 8 * 1024 * 1024 || seconds <= 0) return Optional.empty();
        CompletableFuture<HttpResponse<byte[]>> pending = null;
        try {
            var req = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(seconds))
                    .header("Authorization", "Bearer " + token).header("Content-Type", type)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(data)).build();
            pending = http.sendAsync(req, info -> new BoundedBody());
            var res = pending.get(seconds, TimeUnit.SECONDS);
            if (res.statusCode() != 200 || !res.headers().firstValue("Content-Type").orElse("").split(";", 2)[0].trim().equalsIgnoreCase("application/json")) return Optional.empty();
            return Optional.of(res.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); return Optional.empty();
        } catch (ExecutionException | TimeoutException | RuntimeException e) { return Optional.empty(); }
        finally { if (pending != null && !pending.isDone()) pending.cancel(true); }
    }

    private static final class BoundedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private final CompletableFuture<byte[]> result = new CompletableFuture<>();
        private Flow.Subscription subscription;
        public CompletionStage<byte[]> getBody() { return result; }
        public void onSubscribe(Flow.Subscription s) { subscription = s; s.request(1); }
        public void onNext(List<ByteBuffer> buffers) {
            for (ByteBuffer b : buffers) {
                if (b.remaining() > MAX_RESPONSE - out.size()) {
                    subscription.cancel(); result.completeExceptionally(new IOException("AI response exceeds limit")); return;
                }
                byte[] chunk = new byte[b.remaining()]; b.get(chunk); out.writeBytes(chunk);
            }
            subscription.request(1);
        }
        public void onError(Throwable error) { result.completeExceptionally(error); }
        public void onComplete() { result.complete(out.toByteArray()); }
    }
}
