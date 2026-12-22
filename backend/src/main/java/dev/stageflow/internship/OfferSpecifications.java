package dev.stageflow.internship;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.stageflow.company.Company;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

/**
 * Dynamic search built with the JPA Criteria API: each non-null filter adds one predicate.
 * Values are always bound as parameters -> no SQL injection possible.
 */
public final class OfferSpecifications {

    private OfferSpecifications() { }

    public record SearchCriteria(String q, String city, WorkMode workMode, InternshipType type, RequiredLevel level,
                                 Long categoryId, Long skillId, Boolean paid, Integer maxDuration,
                                 Integer postedWithinDays, Long companyId) { }

    public static Specification<InternshipOffer> openOffers(SearchCriteria c, LocalDate today) {
        List<Specification<InternshipOffer>> specs = new ArrayList<>();
        specs.add((root, query, cb) -> cb.and(
                cb.equal(root.get("status"), OfferStatus.PUBLISHED),
                cb.greaterThanOrEqualTo(root.get("deadline"), today)));

        if (c.q() != null && !c.q().isBlank()) {
            String term = c.q().trim().toLowerCase(Locale.ROOT);
            term = term.substring(0, Math.min(term.length(), 160));
            String like = "%" + term.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            specs.add((root, query, cb) -> {
                Join<InternshipOffer, Company> company = root.join("company");
                return cb.or(
                        cb.like(cb.lower(root.get("title")), like, '!'),
                        cb.like(cb.lower(root.get("summary")), like, '!'),
                        cb.like(cb.lower(company.get("name")), like, '!'));
            });
        }
        if (c.city() != null && !c.city().isBlank()) {
            specs.add((root, query, cb) -> cb.equal(cb.lower(root.get("city")), c.city().trim().toLowerCase(Locale.ROOT)));
        }
        if (c.workMode() != null) specs.add((root, query, cb) -> cb.equal(root.get("workMode"), c.workMode()));
        if (c.type() != null) specs.add((root, query, cb) -> cb.equal(root.get("type"), c.type()));
        if (c.level() != null) specs.add((root, query, cb) -> cb.equal(root.get("level"), c.level()));
        if (c.categoryId() != null) specs.add((root, query, cb) -> cb.equal(root.get("category").get("id"), c.categoryId()));
        if (c.companyId() != null) specs.add((root, query, cb) -> cb.equal(root.get("company").get("id"), c.companyId()));
        if (Boolean.TRUE.equals(c.paid())) specs.add((root, query, cb) -> cb.greaterThan(root.get("stipendMad"), 0));
        if (c.maxDuration() != null) specs.add((root, query, cb) -> cb.le(root.get("durationMonths"), c.maxDuration()));
        if (c.postedWithinDays() != null) {
            Instant since = Instant.now().minus(c.postedWithinDays(), ChronoUnit.DAYS);
            specs.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("publishedAt"), since));
        }
        if (c.skillId() != null) {
            specs.add((root, query, cb) -> {
                Subquery<Long> sq = query.subquery(Long.class);
                var os = sq.from(OfferSkill.class);
                sq.select(os.get("id")).where(cb.equal(os.get("offer"), root), cb.equal(os.get("skill").get("id"), c.skillId()));
                return cb.exists(sq);
            });
        }
        return Specification.allOf(specs);
    }
}
