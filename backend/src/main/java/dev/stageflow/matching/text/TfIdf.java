package dev.stageflow.matching.text;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Classic TF-IDF vector space model (Salton, 1975) with cosine similarity. Local, deterministic, explainable:
 * the similarity of two documents is the sum of per-term contributions, so the top shared terms ARE the explanation.
 *
 * <ul>
 *   <li>tf  = 1 + ln(count)                 (sub-linear: repeating a word 10 times does not count 10 times)</li>
 *   <li>idf = 1 + ln((1 + N) / (1 + df))    (smoothed: rare terms across offers weigh more than common ones)</li>
 *   <li>vectors are L2-normalised, so cosine = dot product, in [0, 1]</li>
 * </ul>
 * This is lexical similarity (shared vocabulary, synonyms merged through the skill dictionary), NOT a neural embedding:
 * it does not know that "frontend" and "user interface" are related unless the dictionary says so.
 */
public final class TfIdf {

    private final Map<String, Double> idf;
    private final double unseenIdf;

    private TfIdf(Map<String, Double> idf, double unseenIdf) {
        this.idf = idf;
        this.unseenIdf = unseenIdf;
    }

    /** Learns document frequencies from a corpus (here: the open offers). */
    public static TfIdf fit(Collection<List<String>> corpus) {
        Map<String, Integer> df = new HashMap<>();
        for (List<String> doc : corpus) {
            for (String term : new HashSet<>(doc)) df.merge(term, 1, Integer::sum);
        }
        int n = corpus.size();
        Map<String, Double> idf = new HashMap<>();
        df.forEach((t, d) -> idf.put(t, 1 + Math.log((1.0 + n) / (1.0 + d))));
        return new TfIdf(Map.copyOf(idf), 1 + Math.log(1.0 + n));
    }

    public Map<String, Double> vector(List<String> terms) {
        Map<String, Integer> counts = new HashMap<>();
        for (String t : terms) counts.merge(t, 1, Integer::sum);
        Map<String, Double> v = new HashMap<>();
        counts.forEach((t, c) -> v.put(t, (1 + Math.log(c)) * idf.getOrDefault(t, unseenIdf)));
        double norm = Math.sqrt(v.values().stream().mapToDouble(x -> x * x).sum());
        if (norm == 0) return Map.of();
        v.replaceAll((t, x) -> x / norm);
        return v;
    }

    public static double cosine(Map<String, Double> a, Map<String, Double> b) {
        Map<String, Double> small = a.size() <= b.size() ? a : b;
        Map<String, Double> large = small == a ? b : a;
        double dot = 0;
        for (Map.Entry<String, Double> e : small.entrySet()) {
            Double other = large.get(e.getKey());
            if (other != null) dot += e.getValue() * other;
        }
        return Math.max(0, Math.min(1, dot));
    }

    /** The terms that contribute most to the similarity (the explanation), best first. */
    public static List<String> topSharedTerms(Map<String, Double> a, Map<String, Double> b, int limit) {
        return a.entrySet().stream()
                .filter(e -> b.containsKey(e.getKey()))
                .sorted(Comparator.comparingDouble((Map.Entry<String, Double> e) -> e.getValue() * b.get(e.getKey())).reversed()
                        .thenComparing(Map.Entry::getKey))
                .limit(limit)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }
}
