import dev.stageflow.ai.PrivateAiTransport;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

public class OfflinePrivateAiCheck {
    private static int count;
    private static void check(boolean v, String name) { if (!v) throw new AssertionError(name); count++; System.out.println("PASS " + name); }
    public static void main(String[] args) throws Exception {
        var transport = new PrivateAiTransport();
        String base = args[0], token = args[1];
        byte[] pdf = Files.readAllBytes(Path.of(args[2]));
        byte[] payload = "{\"profile\":\"Java SQL\",\"offers\":[{\"id\":1,\"text\":\"Java SQL\"}]}".getBytes(StandardCharsets.UTF_8);
        var r = transport.post(URI.create(base+"/v1/match"), token, "application/json", payload, 5);
        check(r.isPresent() && new String(r.get(), StandardCharsets.UTF_8).contains("\"score\": 1.0"), "authenticated Java to Python match");
        check(transport.post(URI.create(base+"/v1/match"), "invalid", "application/json", payload, 5).isEmpty(), "wrong token rejected");
        check(transport.post(URI.create(base+"/v1/extract"), token, "application/pdf", pdf, 45).map(b -> new String(b,StandardCharsets.UTF_8)).filter(s -> s.contains("Docker") && s.contains("ocr")).isPresent(), "real scanned PDF OCR through authenticated Java transport");
        check(transport.post(URI.create(base+"/v1/extract"), token, "application/pdf", new byte[]{1,2}, 5).isEmpty(), "invalid PDF rejected");
        check(transport.post(URI.create(base+"/v1/extract"), token, "application/pdf", new byte[5*1024*1024+1], 5).isEmpty(), "oversized PDF rejected");
        var mock = HttpServer.create(new InetSocketAddress("127.0.0.1",0), 0);
        var executor = Executors.newCachedThreadPool(); mock.setExecutor(executor);
        mock.createContext("/big", x -> { try { x.getResponseHeaders().set("Content-Type","application/json"); x.sendResponseHeaders(200,0); x.getResponseBody().write(new byte[2_000_001]); } finally {x.close();} });
        mock.createContext("/slow", x -> { try { x.getResponseHeaders().set("Content-Type","application/json"); x.sendResponseHeaders(200,0); x.getResponseBody().write(65); x.getResponseBody().flush(); Thread.sleep(3000); } catch(InterruptedException e){Thread.currentThread().interrupt();} finally{x.close();} });
        mock.createContext("/wrong", x -> { try { x.getResponseHeaders().set("Content-Type","text/plain"); x.sendResponseHeaders(200,1); x.getResponseBody().write(65); } finally{x.close();} });
        mock.createContext("/redirect", x -> { try { x.getResponseHeaders().set("Location",base+"/v1/match"); x.sendResponseHeaders(307,-1); } finally{x.close();} });
        mock.start();
        try {
            String m="http://127.0.0.1:"+mock.getAddress().getPort();
            check(transport.post(URI.create(m+"/big"), token,"application/json",payload,5).isEmpty(), "response streaming size bound");
            long start=System.nanoTime();
            check(transport.post(URI.create(m+"/slow"),token,"application/json",payload,1).isEmpty() && (System.nanoTime()-start)<2_500_000_000L,"whole response deadline");
            check(transport.post(URI.create(m+"/wrong"),token,"application/json",payload,5).isEmpty(),"unexpected content type rejected");
            check(transport.post(URI.create(m+"/redirect"),token,"application/json",payload,5).isEmpty(),"redirect rejected");
        } finally {mock.stop(0);executor.shutdownNow();}
        System.out.println("TOTAL PASS: "+count+" isolated transport assertions; no Spring or database tested.");
    }
}
