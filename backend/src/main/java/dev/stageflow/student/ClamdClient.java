package dev.stageflow.student;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

/** ClamAV INSTREAM protocol over a trusted private network. No filenames or metadata are sent. */
public final class ClamdClient {
    public enum Verdict { CLEAN, INFECTED, UNAVAILABLE }
    private ClamdClient() {}
    private static final ScheduledExecutorService DEADLINES = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "clamav-deadline"); t.setDaemon(true); return t;
    });
    public static Verdict scan(String host, int port, byte[] data, int timeoutMs) {
        if (timeoutMs <= 0 || data == null) return Verdict.UNAVAILABLE;
        try (Socket socket = new Socket()) {
            ScheduledFuture<?> deadlineTask = DEADLINES.schedule(() -> {
                try { socket.close(); } catch (IOException ignored) { }
            }, timeoutMs, TimeUnit.MILLISECONDS);
            try {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            socket.setSoTimeout(timeoutMs);
            var out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            out.write("zINSTREAM\0".getBytes(StandardCharsets.US_ASCII));
            for (int pos = 0; pos < data.length; ) {
                int n = Math.min(8192, data.length - pos);
                out.writeInt(n); out.write(data, pos, n); pos += n;
            }
            out.writeInt(0); out.flush();
            var in = socket.getInputStream();
            var response = new ByteArrayOutputStream();
            long deadline = System.nanoTime() + timeoutMs * 1_000_000L;
            while (response.size() < 1024) {
                if (System.nanoTime() >= deadline) return Verdict.UNAVAILABLE;
                int b = in.read();
                if (b < 0) return Verdict.UNAVAILABLE;
                if (b == 0 || b == '\n') {
                    String s = response.toString(StandardCharsets.US_ASCII).trim();
                    if (s.equals("stream: OK")) return Verdict.CLEAN;
                    if (s.startsWith("stream: ") && s.endsWith(" FOUND")) return Verdict.INFECTED;
                    return Verdict.UNAVAILABLE;
                }
                response.write(b);
            }
            } finally { deadlineTask.cancel(false); }
        } catch (IOException | RuntimeException e) { return Verdict.UNAVAILABLE; }
        return Verdict.UNAVAILABLE;
    }
}
