package dev.stageflow.matching;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import dev.stageflow.internship.InternshipOffer;
import dev.stageflow.internship.OfferSkill;
import dev.stageflow.internship.RequiredLevel;
import dev.stageflow.internship.WorkMode;
import dev.stageflow.matching.MatchResult.Criterion;
import dev.stageflow.student.StudentProfile;
import dev.stageflow.student.StudentSkill;
import org.springframework.stereotype.Component;

/**
 * StageFlow Smart Match v1 — deterministic, explicit weights (total = 100):
 *
 * <pre>
 *   skills        55  sum(credit) / sum(weight); must-have weight 1.0, nice-to-have 0.5,
 *                     credit = weight * levelFactor(level 1..5 -> .6 .75 .9 1 1)
 *   domain        10  student's domain == offer category
 *   studyLevel    10  student level >= required (one level below -> half)
 *   location      10  remote, or offer city in student's city / preferred cities (hybrid elsewhere -> half)
 *   type          10  preferred internship type matches (or ANY)
 *   availability   5  available before the offer starts (+15 days tolerance)
 * </pre>
 *
 * Deliberately excluded: gender, age, photo, nationality, name, university prestige.
 * Pure function of (profile, offer, today) -> trivially unit-testable.
 */
@Component
public class MatchingEngine {

    static final int W_SKILLS = 55, W_DOMAIN = 10, W_LEVEL = 10, W_LOCATION = 10, W_TYPE = 10, W_AVAILABILITY = 5;
    private static final double[] LEVEL_FACTOR = {0, 0.6, 0.75, 0.9, 1.0, 1.0};

    public MatchResult match(StudentProfile p, InternshipOffer o, LocalDate today) {
        List<Criterion> criteria = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();

        // ---- 1. Skills ------------------------------------------------------------
        Map<Long, Integer> studentLevels = p.getSkills().stream()
                .collect(Collectors.toMap(s -> s.getSkill().getId(), StudentSkill::getLevel, (a, b) -> a));
        List<String> matched = new ArrayList<>();
        List<String> missingRequired = new ArrayList<>();
        List<String> missingNice = new ArrayList<>();
        double totalWeight = 0, credit = 0;
        for (OfferSkill os : o.getSkills()) {
            double w = os.isRequired() ? 1.0 : 0.5;
            totalWeight += w;
            Integer lvl = studentLevels.get(os.getSkill().getId());
            if (lvl != null) {
                credit += w * LEVEL_FACTOR[Math.max(1, Math.min(5, lvl))];
                matched.add(os.getSkill().getName());
            } else if (os.isRequired()) {
                missingRequired.add(os.getSkill().getName());
            } else {
                missingNice.add(os.getSkill().getName());
            }
        }
        double skillRatio = totalWeight == 0 ? 1.0 : credit / totalWeight;
        criteria.add(new Criterion("skills", "Skills", W_SKILLS, round(W_SKILLS * skillRatio), skillRatio >= 0.7,
                totalWeight == 0 ? "The offer lists no specific skills."
                        : "%d of %d listed skills matched".formatted(matched.size(), o.getSkills().size())));
        if (!missingRequired.isEmpty()) {
            suggestions.add("Build a small project using " + String.join(", ", missingRequired.subList(0, Math.min(2, missingRequired.size())))
                    + " and add it to your profile.");
        }

        // ---- 2. Domain ------------------------------------------------------------
        boolean domainOk = p.getDomain() != null && o.getCategory() != null && Objects.equals(p.getDomain().getId(), o.getCategory().getId());
        criteria.add(new Criterion("domain", "Field of specialization", W_DOMAIN, domainOk ? W_DOMAIN : 0, domainOk,
                o.getCategory() == null ? "Offer has no category." : p.getDomain() == null ? "Set your field of specialization."
                        : domainOk ? "Same field: " + o.getCategory().getName() : "Offer is in " + o.getCategory().getName()));
        if (p.getDomain() == null) suggestions.add("Add your field of specialization to your profile.");

        // ---- 3. Study level -------------------------------------------------------
        double levelRatio;
        String levelDetail;
        if (o.getLevel() == RequiredLevel.ANY) {
            levelRatio = 1; levelDetail = "Open to all levels.";
        } else if (p.getStudyLevel() == null) {
            levelRatio = 0; levelDetail = "Add your study level."; suggestions.add("Add your current study level.");
        } else {
            int diff = (p.getStudyLevel().ordinal() + 1) - o.getLevel().ordinal(); // RequiredLevel has ANY at 0
            levelRatio = diff >= 0 ? 1 : diff == -1 ? 0.5 : 0;
            levelDetail = diff >= 0 ? "Level requirement met." : "Offer targets " + o.getLevel().name().replace("BAC_", "Bac+");
        }
        criteria.add(new Criterion("level", "Study level", W_LEVEL, round(W_LEVEL * levelRatio), levelRatio == 1, levelDetail));

        // ---- 4. Location / work mode ---------------------------------------------
        double locRatio;
        String locDetail;
        List<String> cities = new ArrayList<>(p.preferredCityList());
        if (p.getCity() != null) cities.add(p.getCity());
        boolean cityOk = cities.stream().anyMatch(c -> c.equalsIgnoreCase(o.getCity()));
        if (o.getWorkMode() == WorkMode.REMOTE) {
            locRatio = 1; locDetail = "Fully remote.";
        } else if (cityOk) {
            locRatio = 1; locDetail = o.getCity() + " is in your preferred locations.";
        } else if (o.getWorkMode() == WorkMode.HYBRID) {
            locRatio = 0.5; locDetail = "Hybrid in " + o.getCity() + " (not in your preferred cities).";
        } else {
            locRatio = 0; locDetail = "On-site in " + o.getCity() + ".";
        }
        if (p.getPreferredWorkMode() != null && !"ANY".equals(p.getPreferredWorkMode())
                && !p.getPreferredWorkMode().equals(o.getWorkMode().name())) {
            locRatio *= 0.7;
            locDetail += " Work mode differs from your preference.";
        }
        criteria.add(new Criterion("location", "Location & work mode", W_LOCATION, round(W_LOCATION * locRatio), locRatio >= 0.7, locDetail));

        // ---- 5. Internship type ---------------------------------------------------
        boolean typeOk = p.getPreferredType() == null || "ANY".equals(p.getPreferredType()) || p.getPreferredType().equals(o.getType().name());
        criteria.add(new Criterion("type", "Internship type", W_TYPE, typeOk ? W_TYPE : 0, typeOk,
                typeOk ? o.getType().name() + " fits your preference." : "You prefer " + p.getPreferredType() + "."));

        // ---- 6. Availability ------------------------------------------------------
        double availRatio;
        String availDetail;
        LocalDate start = o.getStartDate() != null ? o.getStartDate() : today;
        if (p.getAvailableFrom() == null) {
            availRatio = 0.5; availDetail = "Add your availability date.";
        } else if (!p.getAvailableFrom().isAfter(start.plusDays(15))) {
            availRatio = 1; availDetail = "Available on time.";
        } else {
            availRatio = 0; availDetail = "Available after the expected start date.";
        }
        criteria.add(new Criterion("availability", "Availability", W_AVAILABILITY, round(W_AVAILABILITY * availRatio), availRatio == 1, availDetail));

        double total = criteria.stream().mapToDouble(Criterion::earned).sum();
        int score = (int) Math.round(Math.max(0, Math.min(100, total)));
        return new MatchResult(score, band(score), criteria, matched, missingRequired, missingNice, suggestions);
    }

    static String band(int score) {
        return MatchResult.bandFor(score);
    }

    private static double round(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
