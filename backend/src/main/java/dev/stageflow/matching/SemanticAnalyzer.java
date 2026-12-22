package dev.stageflow.matching;

import java.util.*;

import dev.stageflow.internship.InternshipOffer;
import dev.stageflow.internship.OfferSkill;
import dev.stageflow.matching.MatchResult.SemanticInsight;
import dev.stageflow.matching.text.TextNormalizer;
import dev.stageflow.matching.text.TfIdf;
import dev.stageflow.student.ResumeRepository;
import dev.stageflow.student.StudentProfile;
import dev.stageflow.student.StudentSkill;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

/**
 * Text side of Smart Match 2.0: compares the student's own words (headline, bio, declared skills, most recent CV text)
 * with offer texts. Similarity is RELATIVE: an offer gets the share of open offers that are less similar to the student
 * (a percentile), which is robust to how long a CV is. Requires a corpus of at least {@value #MIN_CORPUS} open offers and
 * at least {@value #MIN_STUDENT_TERMS} meaningful words from the student; otherwise text similarity is not used.
 */
@Component
public class SemanticAnalyzer {

    static final int MIN_STUDENT_TERMS = 15;
    static final int MIN_CORPUS = 5;
    /** Not enough words in headline + bio + CV: add a CV (PDF with selectable text) or a longer bio. */
    public static final String NOTE_NO_PROFILE_TEXT = "NO_PROFILE_TEXT";
    /** Fewer than MIN_CORPUS open offers: a percentile would be meaningless. */
    public static final String NOTE_SMALL_CORPUS = "SMALL_CORPUS";

    /** The student side, computed once per request and reused for every offer. */
    public record StudentText(Map<String, Double> vector, int termCount, Set<Long> declaredSkillIds, LinkedHashMap<Long, String> textSkills) { }

    public record Analysis(Double ratio, SemanticInsight insight) { }

    private final OfferCorpus corpus;
    private final ResumeRepository resumes;

    public SemanticAnalyzer(OfferCorpus corpus, ResumeRepository resumes) {
        this.corpus = corpus;
        this.resumes = resumes;
    }

    /** Private, same-host worker input. Never expose raw CV text through an API response. */
    public String privateProfileText(StudentProfile p) {
        String cv = resumes.latestExtractedText(p.getId(), PageRequest.of(0, 1)).stream().findFirst().orElse("");
        String skills = String.join(". ", p.getSkills().stream().map(s -> s.getSkill().getName()).toList());
        String text = skills + ". " + Objects.toString(p.getHeadline(), "") + ". " + Objects.toString(p.getBio(), "") + ". " + cv;
        return text.substring(0, Math.min(65000, text.length()));
    }

    public Set<String> conceptProfile(StudentProfile p) {
        String cv = resumes.latestExtractedText(p.getId(), PageRequest.of(0, 1)).stream().findFirst().orElse("");
        Set<String> result = new TreeSet<>(dev.stageflow.matching.text.ConceptMatcher.profileConcepts(
                Objects.toString(p.getHeadline(), "") + ". " + Objects.toString(p.getBio(), "") + ". " + cv));
        p.getSkills().forEach(s -> result.addAll(dev.stageflow.matching.text.ConceptMatcher.concepts(s.getSkill().getName())));
        return Collections.unmodifiableSet(result);
    }

    public OfferCorpus.Snapshot snapshot() {
        return corpus.snapshot();
    }

    public StudentText studentText(StudentProfile p, OfferCorpus.Snapshot snap) {
        String cv = resumes.latestExtractedText(p.getId(), PageRequest.of(0, 1)).stream().findFirst().orElse("");
        StringBuilder sb = new StringBuilder();
        sb.append(Objects.toString(p.getHeadline(), "")).append(". ").append(Objects.toString(p.getBio(), "")).append(". ");
        for (StudentSkill s : p.getSkills()) sb.append(s.getSkill().getName()).append(". ");
        sb.append(cv);
        // The student's own name must never create similarity (it is not a qualification).
        Set<String> nameWords = new HashSet<>(TextNormalizer.words(p.getUser().getFullName()));
        List<String> terms = snap.index().terms(sb.toString(), nameWords, new HashMap<>());
        Set<Long> declared = new HashSet<>();
        for (StudentSkill s : p.getSkills()) declared.add(s.getSkill().getId());
        LinkedHashMap<Long, String> textSkills = snap.index().find(p.getHeadline() + ". " + p.getBio() + ". " + cv);
        return new StudentText(snap.model().vector(terms), terms.size(), declared, textSkills);
    }

    /** Analyses several offers at once (the percentile needs the similarities to the whole open-offer pool). */
    public Map<Long, Analysis> analyze(StudentText student, Collection<InternshipOffer> offers, OfferCorpus.Snapshot snap) {
        List<String> cvSkillsNotInProfile = student.textSkills().entrySet().stream()
                .filter(e -> !student.declaredSkillIds().contains(e.getKey())).map(Map.Entry::getValue).limit(8).toList();
        // Codes (translated by the frontend): why text similarity is not used for this student.
        String note = student.termCount() < MIN_STUDENT_TERMS ? NOTE_NO_PROFILE_TEXT
                : snap.vectors().size() < MIN_CORPUS ? NOTE_SMALL_CORPUS : null;

        double[] pool = snap.vectors().values().stream().mapToDouble(v -> TfIdf.cosine(student.vector(), v)).sorted().toArray();
        Map<Long, Analysis> out = new HashMap<>();
        for (InternshipOffer o : offers) {
            Set<Long> tagged = new HashSet<>();
            for (OfferSkill s : o.getSkills()) tagged.add(s.getSkill().getId());
            List<String> offerTextSkills = snap.index().find(OfferCorpus.documentOf(o)).entrySet().stream()
                    .filter(e -> !tagged.contains(e.getKey())).map(Map.Entry::getValue).limit(6).toList();
            if (note != null) {
                out.put(o.getId(), new Analysis(null, new SemanticInsight(null, List.of(), cvSkillsNotInProfile, offerTextSkills, note)));
                continue;
            }
            Map<String, Double> ov = snap.vectorOf(o);
            double cos = TfIdf.cosine(student.vector(), ov);
            double ratio = cos <= 0 ? 0 : percentile(pool, cos, snap.vectors().containsKey(o.getId()));
            List<String> shared = TfIdf.topSharedTerms(student.vector(), ov, 6).stream()
                    .map(t -> snap.labels().getOrDefault(t, t)).toList();
            out.put(o.getId(), new Analysis(ratio, new SemanticInsight((int) Math.round(ratio * 100), shared, cvSkillsNotInProfile, offerTextSkills, null)));
        }
        return out;
    }

    /** Share of pool offers strictly less similar than {@code value} (ties count half). {@code member}: value is itself in the pool. */
    static double percentile(double[] sortedPool, double value, boolean member) {
        int n = sortedPool.length - (member ? 1 : 0);
        if (n <= 0) return 1;
        int below = 0, equal = 0;
        for (double x : sortedPool) {
            if (x < value - 1e-12) below++;
            else if (Math.abs(x - value) <= 1e-12) equal++;
        }
        if (member) equal--; // do not compare the offer with itself
        return Math.max(0, Math.min(1, (below + 0.5 * equal) / n));
    }
}
