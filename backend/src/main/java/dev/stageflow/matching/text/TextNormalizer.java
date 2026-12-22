package dev.stageflow.matching.text;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Turns free text (CV, bio, offer description) into comparable tokens. Pure functions, no state.
 *
 * <ol>
 *   <li>lower case, accents removed ("Sécurité" -> "securite"), so French and English spellings meet;</li>
 *   <li>every character except a-z, 0-9, '+' and '#' becomes a space ("Node.js" -> "node js", "C++" stays "c++");</li>
 *   <li>{@link #tokens} additionally drops numbers, 1-letter tokens, EN/FR stop words and SENSITIVE words.</li>
 * </ol>
 * Sensitive words (gender, age, family status, nationality, religion…) are removed BEFORE any similarity is computed:
 * a CV and an offer must never become "closer" because both mention such an attribute.
 */
public final class TextNormalizer {

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_WORD = Pattern.compile("[^a-z0-9+#]+");

    static final Set<String> STOP_WORDS = Set.copyOf(List.of( // copyOf: tolerates words shared by EN and FR
            // English
            "a", "an", "the", "and", "or", "but", "of", "to", "in", "on", "at", "for", "with", "by", "from", "as", "is", "are", "was",
            "were", "be", "been", "being", "have", "has", "had", "do", "does", "did", "will", "would", "can", "could", "should", "may",
            "might", "must", "this", "that", "these", "those", "it", "its", "we", "you", "your", "our", "they", "their", "he", "she",
            "his", "her", "i", "me", "my", "us", "them", "who", "what", "which", "when", "where", "how", "why", "not", "no", "yes",
            "all", "any", "some", "more", "most", "other", "into", "about", "over", "than", "then", "also", "very", "so", "such",
            "up", "out", "if", "each", "both", "per", "via", "etc", "using", "use", "used", "work", "working", "able", "strong",
            "good", "great", "new", "including", "within", "across", "well", "experience", "knowledge", "skills", "skill", "plus",
            // French
            "le", "la", "les", "un", "une", "des", "du", "de", "et", "ou", "mais", "donc", "car", "ni", "au", "aux", "en", "dans",
            "sur", "sous", "par", "pour", "avec", "sans", "chez", "entre", "vers", "ce", "cet", "cette", "ces", "il", "elle", "ils",
            "elles", "nous", "vous", "je", "tu", "on", "qui", "que", "quoi", "dont", "est", "sont", "etre", "avoir", "a", "ont",
            "son", "sa", "ses", "leur", "leurs", "notre", "nos", "votre", "vos", "mon", "ma", "mes", "plus", "moins", "tres", "bien",
            "aussi", "comme", "tout", "tous", "toute", "toutes", "se", "ne", "pas", "si", "ainsi", "afin", "lors", "selon",
            "connaissance", "connaissances", "competences", "competence", "experience", "maitrise", "bonne", "bonnes", "bon"));

    /** Never used for similarity (non-exhaustive; see docs/SMART_MATCH.md "Fairness"). */
    static final Set<String> SENSITIVE_WORDS = Set.copyOf(List.of(
            "male", "female", "man", "woman", "men", "women", "gender", "sexe", "homme", "femme", "hommes", "femmes", "genre",
            "age", "ans", "years", "old", "married", "single", "marie", "mariee", "celibataire", "divorce", "children", "enfants",
            "nationality", "nationalite", "citizen", "citizenship", "nationalities", "religion", "muslim", "christian", "jewish",
            "musulman", "musulmane", "chretien", "juif", "pregnant", "enceinte", "disability", "handicap", "photo", "born", "ne", "nee",
            "birth", "naissance", "marital", "matrimoniale", "situation", "moroccan", "marocain", "marocaine", "french", "francaise"));

    /**
     * Words about the platform itself, not about skills or jobs. The demo dataset labels every offer and CV
     * "fictional demo … StageFlow": without this list those labels would make every demo CV look similar to every offer.
     */
    static final Set<String> PLATFORM_WORDS = Set.of("stageflow", "fictional", "demo", "generated");

    private TextNormalizer() { }

    /** Normalized text, keeping every word (used for skill phrase matching). */
    public static String normalize(String text) {
        if (text == null || text.isBlank()) return "";
        String s = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        s = MARKS.matcher(s).replaceAll("");
        return NON_WORD.matcher(s).replaceAll(" ").trim();
    }

    /** All normalized words, in order (for phrase matching). */
    public static List<String> words(String text) {
        String n = normalize(text);
        return n.isEmpty() ? List.of() : List.of(n.split(" "));
    }

    /** Content tokens for similarity: no numbers, no 1-letter tokens, no stop words, no sensitive words. */
    public static List<String> tokens(String text) {
        List<String> out = new ArrayList<>();
        for (String w : words(text)) {
            if (isContent(w)) out.add(w);
        }
        return out;
    }

    /** A normalized word that may carry meaning for similarity. */
    public static boolean isContent(String w) {
        if (w.length() < 2) return false; // "c" of "c'est"; the C language is detected by the skill dictionary instead
        if (w.chars().allMatch(Character::isDigit)) return false; // years, ages, phone numbers
        return !STOP_WORDS.contains(w) && !SENSITIVE_WORDS.contains(w) && !PLATFORM_WORDS.contains(w);
    }
}
