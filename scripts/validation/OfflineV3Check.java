package dev.stageflow.matching;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import dev.stageflow.matching.text.ConceptMatcher;
import dev.stageflow.student.ClamdClient;

public class OfflineV3Check {
    private static int count;
    private static void check(boolean value, String name) { if (!value) throw new AssertionError(name); System.out.println("PASS " + name); count++; }
    private static double value(String a, String b) { return Objects.requireNonNull(ConceptMatcher.compare(a,b).similarity()); }
    private static ClamdClient.Verdict mockScan(String reply) throws Exception {
        byte[] original = "%PDF-1.7\nfixture".getBytes(StandardCharsets.US_ASCII);
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            var worker = CompletableFuture.runAsync(() -> {
                try (Socket client = server.accept()) {
                    var in = new DataInputStream(client.getInputStream());
                    if (!Arrays.equals(in.readNBytes(10), "zINSTREAM\0".getBytes(StandardCharsets.US_ASCII))) throw new AssertionError("command");
                    var bytes = new ByteArrayOutputStream();
                    int n;
                    while ((n = in.readInt()) != 0) { if (n < 0 || n > 8192) throw new AssertionError("chunk"); bytes.write(in.readNBytes(n)); }
                    if (!Arrays.equals(bytes.toByteArray(), original)) throw new AssertionError("payload mismatch");
                    client.getOutputStream().write(reply.getBytes(StandardCharsets.US_ASCII));
                } catch (IOException e) { throw new UncheckedIOException(e); }
            });
            var verdict = ClamdClient.scan(server.getInetAddress().getHostAddress(), server.getLocalPort(), original, 2000);
            worker.get(3, TimeUnit.SECONDS);
            return verdict;
        }
    }
    public static void main(String[] args) throws Exception {
        check(value("apprentissage automatique, analyse des données", "machine learning and data analysis") == 1, "French/English synonyms");
        check(value("تعلم الآلة، تحليل البيانات", "machine learning and data analytics") == 1, "Arabic/English synonyms");
        check(value("k8s, Docker", "Kubernetes and Docker") == 1, "Kubernetes alias");
        check(value("Java Python", "JavaScript Docker") == 0, "whole-token match and no unrelated overlap");
        check(value("Java Python Java Java Java", "Java Python") == 1, "keyword repetition invariant");
        check(value("Java Python woman Moroccan", "Java Python man French") == 1, "irrelevant demographic words do not change concept score");
        check(ConceptMatcher.compare("Java", "Java Python").similarity() == null, "insufficient profile fallback");
        check(ConceptMatcher.compare("Java Python", "Java").similarity() == null, "insufficient offer fallback");
        check(ConceptMatcher.concepts(null).isEmpty(), "null input");
        check(Math.abs(value("Java Python SQL", "Java Python") - 2/Math.sqrt(6)) < 1e-12, "absolute binary cosine");
        check(ConceptMatcher.profileConcepts("I do not know Java or Python; learning them").isEmpty(), "C27 negative evidence excluded");
        check(ConceptMatcher.profileConcepts("I have no experience with Docker or Linux").isEmpty(), "C28 negative evidence excluded");
        check(ConceptMatcher.profileConcepts("Java, SQL. No experience with Docker or Linux").equals(Set.of("Java", "SQL")), "positive clause preserved");
        check(ConceptMatcher.profileConcepts("Je ne maîtrise pas Docker mais Java SQL").equals(Set.of("Java", "SQL")), "French contrast and negation");
        check(ConceptMatcher.profileConcepts("لا أعرف Docker أو Linux. Java SQL").equals(Set.of("Java", "SQL")), "Arabic negation");
        check(value("essais textiles, solidité des couleurs", "Textile testing and colorfastness") == 1, "textile multilingual concepts");
        check(value("gestion de chantier, calcul de structures", "construction management structural analysis") == 1, "civil engineering concepts");
        check(value("gestion des stocks, achats", "inventory management procurement") == 1, "logistics concepts");
        check(value("machine learning and deep learning", "machine learning deep learning") == 1, "technical learning names are not learning goals");
        check(ConceptMatcher.profileConcepts("I am learning Docker and Linux").isEmpty(), "learning goal excluded");
        check(ConceptMatcher.profileConcepts("Not only Java but also SQL").equals(Set.of("Java", "SQL")), "additive not only");
        check(ConceptMatcher.profileConcepts("Java and SQL, learning Python").equals(Set.of("Java", "SQL")), "learning scope");
        check(ConceptMatcher.profileConcepts("Java: beginner, Python: advanced").equals(Set.of("Python")), "explicit skill levels");
        check(ConceptMatcher.profileConcepts("I know Java. I do not know Java").isEmpty(), "contradictory evidence excluded");
        check(ConceptMatcher.profileConcepts("No experience with Java, SQL, Docker").isEmpty(), "negation across list");
        var rules = new MatchResult(70, "GOOD", List.of(new MatchResult.Criterion("skills", "Skills", 55, 40, true, ""),new MatchResult.Criterion("domain","Field",10,10,true,""),new MatchResult.Criterion("level","Level",10,10,true,""),new MatchResult.Criterion("location","Location",10,5,false,""),new MatchResult.Criterion("type","Type",10,5,false,""),new MatchResult.Criterion("availability","Availability",5,0,false,"")),List.of("Java"),List.of("SQL"),List.of(),List.of());
        var result = ConceptScore.combine(rules, ConceptMatcher.compare("Java Python", "Java Python"));
        check(result.engine().equals("concepts-v3") && result.score()==76 && result.criteria().stream().mapToInt(MatchResult.Criterion::weight).sum()==100,"80/20 score, exact weights");
        check(result.missingRequiredSkills().equals(rules.missingRequiredSkills()), "CV mentions do not verify missing required skills");
        check(ConceptScore.combine(rules, ConceptMatcher.compare("Java", "Python")).score()==70, "rules score preserved on fallback");
        check(result.semantic().similarityPercentile()==null, "no misleading percentile");
        check(mockScan("stream: OK\0")==ClamdClient.Verdict.CLEAN, "scanner clean response and exact wire bytes");
        check(mockScan("stream: Test-Signature FOUND\0")==ClamdClient.Verdict.INFECTED, "scanner infected response (simulated)");
        check(mockScan("stream: size limit exceeded ERROR\0")==ClamdClient.Verdict.UNAVAILABLE, "scanner error fail closed");
        check(mockScan("garbage\0")==ClamdClient.Verdict.UNAVAILABLE, "scanner malformed response fail closed");
        try (ServerSocket server = new ServerSocket(0,1,InetAddress.getLoopbackAddress())) {
            var worker = CompletableFuture.runAsync(() -> { try (Socket client=server.accept()) { Thread.sleep(350); } catch(Exception ignored) {} });
            check(ClamdClient.scan(server.getInetAddress().getHostAddress(), server.getLocalPort(), new byte[16], 100)==ClamdClient.Verdict.UNAVAILABLE, "scanner deadline fail closed");
            worker.get(2, TimeUnit.SECONDS);
        }
        System.out.println("TOTAL PASS: " + count + " isolated assertions; no Spring, database or real antivirus daemon tested.");
        if (args.length > 0) {
            for (String line: Files.readAllLines(Path.of(args[0]), StandardCharsets.UTF_8).subList(1, Files.readAllLines(Path.of(args[0])).size())) {
                String[] row=line.split("\t",-1);
                var match=ConceptMatcher.compare(row[2], row[3]);
                System.out.println("BENCH\t"+row[0]+"\t"+row[1]+"\t"+match.similarity());
            }
        }
    }
}
