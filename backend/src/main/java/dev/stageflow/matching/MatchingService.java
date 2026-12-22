package dev.stageflow.matching;

import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

import dev.stageflow.application.ApplicationRepository;
import dev.stageflow.ai.NlpClient;
import dev.stageflow.catalog.Skill;
import dev.stageflow.catalog.SkillFamily;
import dev.stageflow.internship.InternshipOffer;
import dev.stageflow.internship.InternshipOfferRepository;
import dev.stageflow.internship.OfferDtos.OfferCard;
import dev.stageflow.internship.OfferSkill;
import dev.stageflow.shared.exception.NotFoundException;
import dev.stageflow.student.StudentProfile;
import dev.stageflow.student.StudentProfileLoader;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MatchingService {

    public record Recommendation(OfferCard offer, int score, String band, List<String> reasons) { }

    public record SkillDemand(Long skillId, String name, SkillFamily family, long demand, boolean owned, Integer level) { }

    public record SkillGapReport(int offersAnalyzed, List<SkillDemand> topDemanded, List<SkillDemand> missing,
                                 List<SkillDemand> strengths, List<String> projectIdeas, Map<String, Double> familyCoverage) { }

    private static final int POOL_SIZE = 300;

    private final MatchingEngine engine;
    private final SemanticAnalyzer semantic;
    private final InternshipOfferRepository offers;
    private final ApplicationRepository applications;
    private final StudentProfileLoader profiles;
    private final Clock clock;
    private final boolean hybrid;
    private final boolean concepts;
    private final boolean python;
    private final NlpClient nlp;

    public MatchingService(MatchingEngine engine, SemanticAnalyzer semantic, InternshipOfferRepository offers, ApplicationRepository applications,
                           StudentProfileLoader profiles, Clock clock, NlpClient nlp,
                           @org.springframework.beans.factory.annotation.Value("${stageflow.matching.mode:hybrid}") String mode) {
        this.engine = engine;
        this.semantic = semantic;
        this.offers = offers;
        this.applications = applications;
        this.profiles = profiles;
        this.clock = clock;
        this.nlp = nlp;
        this.python = "python".equalsIgnoreCase(mode);
        if (python && !nlp.enabled()) throw new IllegalArgumentException("Python matching requires the private AI service URL and token");
        this.hybrid = !"rules".equalsIgnoreCase(mode);
        this.concepts = "concepts".equalsIgnoreCase(mode);
        if (!Set.of("rules", "hybrid", "concepts", "python").contains(mode.toLowerCase(Locale.ROOT)))
            throw new IllegalArgumentException("Unknown matching mode");
    }

    /**
     * Student-facing score. hybrid (default): rules-v1 re-weighted to 80 + text similarity 20 (Smart Match 2.0).
     * rules: exactly the v1 result. Recruiters always see the rules-v1 score (see RecruiterApplicationService).
     */
    @Transactional(readOnly = true)
    public MatchResult matchForOffer(Long userId, Long offerId) {
        StudentProfile p = profiles.withSkills(userId);
        InternshipOffer o = offers.findWithCompanyById(offerId).filter(InternshipOffer::isPubliclyVisible)
                .orElseThrow(() -> new NotFoundException("Offer not found."));
        return scoreAll(p, List.of(o), LocalDate.now(clock)).get(o.getId());
    }

    private Map<Long, MatchResult> scoreAll(StudentProfile p, List<InternshipOffer> list, LocalDate today) {
        Map<Long, MatchResult> out = new HashMap<>();
        if (!hybrid) {
            list.forEach(o -> out.put(o.getId(), engine.match(p, o, today)));
            return out;
        }
        if (python) {
            // One bounded batch per recommendation request, never one remote call per offer.
            // Only student-facing recommendations use the experimental engine.
            var inputs = list.stream().map(o -> new NlpClient.Offer(o.getId(), bounded(OfferCorpus.documentOf(o), 10000))).toList();
            var response = nlp.match(semantic.privateProfileText(p), inputs);
            Map<Long, NlpClient.Match> matches = new HashMap<>();
            response.filter(r -> "python-concepts-v1".equals(r.engine()) && r.results() != null)
                    .ifPresent(r -> r.results().stream().filter(Objects::nonNull).forEach(m -> matches.put(m.id(), m)));
            for (InternshipOffer o : list) {
                var rules = engine.match(p, o, today);
                var m = matches.get(o.getId());
                if (m == null || m.shared() == null || (m.score() != null && (!Double.isFinite(m.score()) || m.score() < 0 || m.score() > 1))) {
                    out.put(o.getId(), ConceptScore.unavailable(rules));
                } else {
                    var result = new dev.stageflow.matching.text.ConceptMatcher.Result(m.score(), m.shared(), m.profileConcepts(), m.offerConcepts());
                    out.put(o.getId(), ConceptScore.combine(rules, result, MatchResult.PYTHON_CONCEPTS_V1));
                }
            }
            return out;
        }
        if (concepts) {
            var profile = semantic.conceptProfile(p);
            for (InternshipOffer o : list) {
                var a = dev.stageflow.matching.text.ConceptMatcher.compare(profile,
                        dev.stageflow.matching.text.ConceptMatcher.concepts(OfferCorpus.documentOf(o)));
                out.put(o.getId(), ConceptScore.combine(engine.match(p, o, today), a));
            }
            return out;
        }
        OfferCorpus.Snapshot snap = semantic.snapshot();
        SemanticAnalyzer.StudentText student = semantic.studentText(p, snap);
        Map<Long, SemanticAnalyzer.Analysis> analyses = semantic.analyze(student, list, snap);
        for (InternshipOffer o : list) {
            SemanticAnalyzer.Analysis a = analyses.get(o.getId());
            out.put(o.getId(), HybridMatcher.combine(engine.match(p, o, today), a.ratio(), a.insight()));
        }
        return out;
    }

    private static String bounded(String value, int max) { return value.substring(0, Math.min(max, value.length())); }

    /** Scores every open offer the student hasn't applied to and returns the best ones with their top reasons. */
    @Transactional(readOnly = true)
    public List<Recommendation> recommendations(Long userId, int limit) {
        StudentProfile p = profiles.withSkills(userId);
        LocalDate today = LocalDate.now(clock);
        Set<Long> applied = new HashSet<>(applications.findOfferIdsByStudent(p.getId()));
        List<InternshipOffer> candidates = offers.findOpen(today, PageRequest.of(0, POOL_SIZE)).stream()
                .filter(o -> !applied.contains(o.getId())).toList();
        Map<Long, MatchResult> scores = scoreAll(p, candidates, today);
        return candidates.stream()
                .map(o -> Map.entry(o, scores.get(o.getId())))
                .sorted(Comparator.comparingInt((Map.Entry<InternshipOffer, MatchResult> e) -> e.getValue().score()).reversed()
                        .thenComparing(e -> e.getKey().getDeadline()))
                .limit(limit)
                .map(e -> new Recommendation(OfferCard.from(e.getKey()), e.getValue().score(), e.getValue().band(), reasons(e.getValue())))
                .toList();
    }

    private List<String> reasons(MatchResult r) {
        List<String> out = new ArrayList<>();
        if (!r.matchedSkills().isEmpty()) {
            out.add("You know " + String.join(", ", r.matchedSkills().subList(0, Math.min(3, r.matchedSkills().size()))));
        }
        r.criteria().stream().filter(c -> c.satisfied() && !c.key().equals("skills") && !c.key().equals("text")).limit(2)
                .forEach(c -> out.add(c.detail()));
        if (r.semantic() != null && r.semantic().similarityPercentile() != null && r.semantic().similarityPercentile() >= 60
                && !r.semantic().sharedTerms().isEmpty()) {
            out.add("Your profile talks about " + String.join(", ", r.semantic().sharedTerms().subList(0, Math.min(3, r.semantic().sharedTerms().size()))));
        }
        if (!r.missingRequiredSkills().isEmpty()) out.add("To learn: " + r.missingRequiredSkills().getFirst());
        return out;
    }

    /**
     * Skill Gap Analyzer: demand = number of open offers (in the student's field when set) requiring each skill.
     * Compared against the student's own skills. Statistics only — no prediction.
     */
    @Transactional(readOnly = true)
    public SkillGapReport skillGap(Long userId) {
        StudentProfile p = profiles.withSkills(userId);
        LocalDate today = LocalDate.now(clock);
        List<InternshipOffer> pool = offers.findOpen(today, PageRequest.of(0, POOL_SIZE));
        if (p.getDomain() != null) {
            List<InternshipOffer> inField = pool.stream()
                    .filter(o -> o.getCategory() != null && o.getCategory().getId().equals(p.getDomain().getId())).toList();
            if (inField.size() >= 3) pool = inField;
        }
        Map<Long, Integer> owned = p.getSkills().stream().collect(Collectors.toMap(s -> s.getSkill().getId(), s -> s.getLevel(), (a, b) -> a));
        Map<Long, Skill> skillById = new HashMap<>();
        Map<Long, Long> demand = new HashMap<>();
        for (InternshipOffer o : pool) {
            for (OfferSkill os : o.getSkills()) {
                skillById.putIfAbsent(os.getSkill().getId(), os.getSkill());
                demand.merge(os.getSkill().getId(), 1L, Long::sum);
            }
        }
        List<SkillDemand> ranked = demand.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed())
                .map(e -> {
                    Skill s = skillById.get(e.getKey());
                    return new SkillDemand(s.getId(), s.getName(), s.getFamily(), e.getValue(), owned.containsKey(s.getId()), owned.get(s.getId()));
                }).toList();
        List<SkillDemand> missing = ranked.stream().filter(d -> !d.owned()).limit(8).toList();
        List<SkillDemand> strengths = ranked.stream().filter(SkillDemand::owned).limit(8).toList();

        Map<String, Double> coverage = new LinkedHashMap<>();
        Map<SkillFamily, List<SkillDemand>> byFamily = ranked.stream().collect(Collectors.groupingBy(SkillDemand::family));
        byFamily.forEach((fam, list) -> {
            long need = list.stream().mapToLong(SkillDemand::demand).sum();
            long have = list.stream().filter(SkillDemand::owned).mapToLong(SkillDemand::demand).sum();
            coverage.put(fam.name(), need == 0 ? 0 : Math.round(100.0 * have / need) / 1.0);
        });

        List<String> ideas = missing.stream().limit(3).map(d -> projectIdea(d.name(), d.family())).toList();
        return new SkillGapReport(pool.size(), ranked.stream().limit(12).toList(), missing, strengths, ideas, coverage);
    }

    private String projectIdea(String skill, SkillFamily family) {
        return switch (family) {
            case FRONTEND -> "Build a responsive dashboard with " + skill + " consuming a public REST API.";
            case BACKEND -> "Expose a small REST API with " + skill + ", with validation, tests and Swagger docs.";
            case DATA_AI -> "Analyse an open dataset with " + skill + " and publish a notebook explaining your findings.";
            case DEVOPS_CLOUD -> "Containerize one of your projects and automate its build with " + skill + ".";
            case MOBILE -> "Ship a small mobile app with " + skill + " (e.g. a habit tracker).";
            case DESIGN -> "Redesign an existing app screen in " + skill + " and document your design decisions.";
            case SECURITY -> "Audit one of your own apps against " + skill + " practices and write up the fixes.";
            case EMBEDDED -> "Prototype a sensor project using " + skill + " on an Arduino or ESP32.";
            case BUSINESS, SOFT_SKILL -> "Highlight " + skill + " through a concrete team project or volunteering experience.";
        };
    }
}
