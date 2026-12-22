package dev.stageflow.matching;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

import dev.stageflow.internship.InternshipOffer;
import dev.stageflow.internship.InternshipOfferRepository;
import dev.stageflow.internship.OfferSkill;
import dev.stageflow.matching.text.SkillDictionary;
import dev.stageflow.matching.text.SkillIndex;
import dev.stageflow.matching.text.TfIdf;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

/**
 * TF-IDF model + vectors of the open offers, rebuilt at most every 5 minutes (derived data: each instance keeps its own,
 * nothing to synchronise between instances). Must be called inside a read transaction (offer skills are lazy).
 */
@Component
public class OfferCorpus {

    static final int POOL_SIZE = 300;
    private static final Duration TTL = Duration.ofMinutes(5);

    /** Immutable snapshot. {@code labels}: canonical skill term -> display name. */
    public record Snapshot(SkillIndex index, TfIdf model, Map<Long, Map<String, Double>> vectors, Map<String, String> labels) {

        public Map<String, Double> vectorOf(InternshipOffer o) {
            Map<String, Double> v = vectors.get(o.getId());
            return v != null ? v : model.vector(index.terms(documentOf(o), Set.of(), new HashMap<>()));
        }
    }

    private final InternshipOfferRepository offers;
    private final SkillDictionary dictionary;
    private final Clock clock;
    private volatile Snapshot snapshot;
    private volatile Instant builtAt = Instant.EPOCH;

    public OfferCorpus(InternshipOfferRepository offers, SkillDictionary dictionary, Clock clock) {
        this.offers = offers;
        this.dictionary = dictionary;
        this.clock = clock;
    }

    public synchronized Snapshot snapshot() {
        Instant now = clock.instant();
        if (snapshot == null || !builtAt.plus(TTL).isAfter(now)) {
            snapshot = build();
            builtAt = now;
        }
        return snapshot;
    }

    /** Forces a rebuild on next use (tests, or after bulk changes). */
    public synchronized void invalidate() {
        snapshot = null;
        builtAt = Instant.EPOCH;
    }

    @org.springframework.transaction.event.TransactionalEventListener(phase = org.springframework.transaction.event.TransactionPhase.AFTER_COMMIT)
    public void onOfferChanged(dev.stageflow.internship.OfferChanged event) {
        invalidate();
    }

    private Snapshot build() {
        SkillIndex index = dictionary.index();
        List<InternshipOffer> pool = offers.findOpen(LocalDate.now(clock), PageRequest.of(0, POOL_SIZE));
        Map<String, String> labels = new HashMap<>();
        Map<Long, List<String>> docs = new LinkedHashMap<>();
        for (InternshipOffer o : pool) docs.put(o.getId(), index.terms(documentOf(o), Set.of(), labels));
        TfIdf model = TfIdf.fit(docs.values());
        Map<Long, Map<String, Double>> vectors = new HashMap<>();
        docs.forEach((id, terms) -> vectors.put(id, model.vector(terms)));
        return new Snapshot(index, model, Map.copyOf(vectors), Map.copyOf(labels));
    }

    /** The text of an offer; the title counts twice (it is the most informative line). */
    static String documentOf(InternshipOffer o) {
        StringBuilder sb = new StringBuilder();
        sb.append(o.getTitle()).append(". ").append(o.getTitle()).append(". ").append(o.getSummary()).append(". ")
                .append(Objects.toString(o.getDescription(), "")).append(". ").append(Objects.toString(o.getMissions(), "")).append(". ")
                .append(Objects.toString(o.getRequirements(), ""));
        for (OfferSkill s : o.getSkills()) sb.append(". ").append(s.getSkill().getName());
        return sb.toString();
    }
}
