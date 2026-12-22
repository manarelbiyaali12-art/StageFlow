package dev.stageflow.matching.text;

import java.util.*;

/**
 * Immutable phrase index: normalized skill name or alias -> catalog skill. Finds skills in free text with a
 * greedy LONGEST match ("react native" wins over "react", "spring boot" over nothing).
 * Pure Java, built once and shared (thread-safe because immutable).
 */
public final class SkillIndex {

    public record SkillRef(long id, String name) { }

    /**
     * Skill NAMES that are also common words or single letters: they are only recognised through their aliases
     * ("golang", "langage c", "dotnet"…). Without this, "c'est" would mean the C language.
     */
    static final Set<String> AMBIGUOUS_NAMES = Set.of("go", "c", "net", "r");

    private final Map<String, SkillRef> phrases;
    private final int maxWords;

    private SkillIndex(Map<String, SkillRef> phrases) {
        this.phrases = Map.copyOf(phrases);
        this.maxWords = phrases.keySet().stream().mapToInt(p -> p.split(" ").length).max().orElse(1);
    }

    /** @param skills id -> display name ; @param aliases normalized alias -> skill id */
    public static SkillIndex build(Map<Long, String> skills, Map<String, Long> aliases) {
        Map<String, SkillRef> phrases = new HashMap<>();
        skills.forEach((id, name) -> {
            String key = TextNormalizer.normalize(name);
            if (!key.isEmpty() && key.length() > 1 && !AMBIGUOUS_NAMES.contains(key)) {
                phrases.putIfAbsent(key, new SkillRef(id, name));
            }
        });
        aliases.forEach((alias, id) -> {
            String name = skills.get(id);
            String key = TextNormalizer.normalize(alias);
            if (name != null && !key.isEmpty()) phrases.putIfAbsent(key, new SkillRef(id, name));
        });
        return new SkillIndex(phrases);
    }

    /** Skills mentioned in the text, in order of first appearance (id -> name). */
    public LinkedHashMap<Long, String> find(String text) {
        List<String> words = TextNormalizer.words(text);
        LinkedHashMap<Long, String> found = new LinkedHashMap<>();
        int i = 0;
        while (i < words.size()) {
            int matched = 0;
            for (int len = Math.min(maxWords, words.size() - i); len >= 1 && matched == 0; len--) {
                SkillRef ref = phrases.get(String.join(" ", words.subList(i, i + len)));
                if (ref != null) {
                    found.putIfAbsent(ref.id(), ref.name());
                    matched = len;
                }
            }
            i += Math.max(1, matched);
        }
        return found;
    }

    /**
     * Terms for similarity: every recognised skill phrase becomes ONE canonical term ("k8s", "kubernetes" -> "kubernetes";
     * "node js" -> "node_js"), other words go through {@link TextNormalizer#isContent} (stop/sensitive words removed).
     * {@code labels} receives a human label for each canonical skill term (for explanations).
     */
    public List<String> terms(String text, Set<String> excludedWords, Map<String, String> labels) {
        List<String> words = TextNormalizer.words(text);
        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < words.size()) {
            int matched = 0;
            for (int len = Math.min(maxWords, words.size() - i); len >= 1 && matched == 0; len--) {
                SkillRef ref = phrases.get(String.join(" ", words.subList(i, i + len)));
                if (ref != null) {
                    String term = TextNormalizer.normalize(ref.name()).replace(' ', '_');
                    out.add(term);
                    labels.putIfAbsent(term, ref.name());
                    matched = len;
                }
            }
            if (matched == 0) {
                String w = words.get(i);
                if (TextNormalizer.isContent(w) && !excludedWords.contains(w)) out.add(w);
                i++;
            } else {
                i += matched;
            }
        }
        return out;
    }

    /** Canonical token for a phrase (used to merge synonyms before computing similarity), or null. */
    public SkillRef lookup(String normalizedPhrase) {
        return phrases.get(normalizedPhrase);
    }

    public int size() {
        return phrases.size();
    }
}
