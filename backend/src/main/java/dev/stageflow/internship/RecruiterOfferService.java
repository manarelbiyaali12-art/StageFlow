package dev.stageflow.internship;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import dev.stageflow.admin.AuditService;
import dev.stageflow.application.Application;
import dev.stageflow.application.ApplicationRepository;
import dev.stageflow.application.ApplicationStatus;
import dev.stageflow.catalog.CategoryRepository;
import dev.stageflow.catalog.Skill;
import dev.stageflow.catalog.SkillRepository;
import dev.stageflow.company.CompanyMember;
import dev.stageflow.company.RecruiterContext;
import dev.stageflow.internship.OfferDtos.*;
import dev.stageflow.shared.exception.BadRequestException;
import dev.stageflow.shared.exception.NotFoundException;
import dev.stageflow.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecruiterOfferService {

    private final InternshipOfferRepository offers;
    private final ApplicationRepository applications;
    private final SkillRepository skills;
    private final CategoryRepository categories;
    private final UserRepository users;
    private final RecruiterContext recruiter;
    private final AuditService audit;
    private final Clock clock;
    private final org.springframework.context.ApplicationEventPublisher events;

    public RecruiterOfferService(InternshipOfferRepository offers, ApplicationRepository applications, SkillRepository skills,
                                 CategoryRepository categories, UserRepository users, RecruiterContext recruiter,
                                 AuditService audit, Clock clock, org.springframework.context.ApplicationEventPublisher events) {
        this.offers = offers;
        this.applications = applications;
        this.skills = skills;
        this.categories = categories;
        this.users = users;
        this.recruiter = recruiter;
        this.audit = audit;
        this.clock = clock;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<RecruiterOffer> list(Long userId) {
        Long companyId = recruiter.companyId(userId);
        Instant weekAgo = Instant.now(clock).minus(7, ChronoUnit.DAYS);
        List<Application> all = applications.findByCompany(companyId);
        return offers.findByCompanyIdOrderByUpdatedAtDesc(companyId).stream().map(o -> {
            long count = all.stream().filter(a -> a.getOffer().getId().equals(o.getId())).count();
            long fresh = all.stream().filter(a -> a.getOffer().getId().equals(o.getId()) && a.getSubmittedAt().isAfter(weekAgo)).count();
            return toRecruiterOffer(o, count, fresh);
        }).toList();
    }

    @Transactional(readOnly = true)
    public RecruiterOffer get(Long userId, Long offerId) {
        InternshipOffer o = owned(userId, offerId);
        return toRecruiterOffer(o, applications.countByOfferId(o.getId()), applications.countByOfferIdAndStatus(o.getId(), ApplicationStatus.SUBMITTED));
    }

    @Transactional
    public RecruiterOffer create(Long userId, OfferUpsertRequest r) {
        CompanyMember m = recruiter.membership(userId);
        InternshipOffer o = new InternshipOffer(m.getCompany(), users.getReferenceById(userId));
        apply(o, r);
        offers.save(o);
        audit.log(userId, "OFFER_CREATED", "OFFER", o.getId(), o.getTitle());
        return toRecruiterOffer(o, 0, 0);
    }

    @Transactional
    public RecruiterOffer update(Long userId, Long offerId, OfferUpsertRequest r) {
        InternshipOffer o = owned(userId, offerId);
        if (o.getStatus() == OfferStatus.ARCHIVED) {
            throw new BadRequestException("archived", "Archived offers are read-only.");
        }
        apply(o, r);
        events.publishEvent(new OfferChanged());
        return toRecruiterOffer(o, applications.countByOfferId(o.getId()), 0);
    }

    @Transactional
    public RecruiterOffer transition(Long userId, Long offerId, OfferStatus target) {
        InternshipOffer o = owned(userId, offerId);
        if (!target.isUserSelectable() && target != OfferStatus.ARCHIVED) {
            throw new BadRequestException("invalid-target", "This status is managed by the system.");
        }
        OfferStatus before = o.getStatus();
        o.transitionTo(target, LocalDate.now(clock));
        events.publishEvent(new OfferChanged());
        audit.log(userId, "OFFER_STATUS_CHANGED", "OFFER", o.getId(), before + " -> " + target);
        return toRecruiterOffer(o, applications.countByOfferId(o.getId()), 0);
    }

    /** Duplicates an offer as a new DRAFT with a deadline pushed one month ahead. */
    @Transactional
    public RecruiterOffer duplicate(Long userId, Long offerId) {
        InternshipOffer src = owned(userId, offerId);
        InternshipOffer copy = new InternshipOffer(src.getCompany(), users.getReferenceById(userId));
        copy.setTitle(src.getTitle() + " (copy)");
        copy.setSummary(src.getSummary());
        copy.setDescription(src.getDescription());
        copy.setMissions(src.getMissions());
        copy.setRequirements(src.getRequirements());
        copy.setCity(src.getCity());
        copy.setWorkMode(src.getWorkMode());
        copy.setType(src.getType());
        copy.setLevel(src.getLevel());
        copy.setDurationMonths(src.getDurationMonths());
        copy.setStipendMad(src.getStipendMad());
        copy.setPositions(src.getPositions());
        copy.setCategory(src.getCategory());
        LocalDate today = LocalDate.now(clock);
        copy.setDeadline(src.getDeadline().isAfter(today) ? src.getDeadline() : today.plusMonths(1));
        copy.setStartDate(src.getStartDate());
        copy.replaceSkills(src.getSkills().stream().map(s -> new OfferSkill(copy, s.getSkill(), s.isRequired())).toList());
        offers.save(copy);
        audit.log(userId, "OFFER_DUPLICATED", "OFFER", copy.getId(), "from " + src.getId());
        return toRecruiterOffer(copy, 0, 0);
    }

    /** Ownership check: an offer of another company is reported as "not found" (no information leak). */
    public InternshipOffer owned(Long userId, Long offerId) {
        return offers.findByIdAndCompanyId(offerId, recruiter.companyId(userId))
                .orElseThrow(() -> new NotFoundException("Offer not found."));
    }

    private void apply(InternshipOffer o, OfferUpsertRequest r) {
        o.setTitle(r.title().trim());
        o.setSummary(r.summary().trim());
        o.setDescription(r.description().trim());
        o.setMissions(r.missions());
        o.setRequirements(r.requirements());
        o.setCity(r.city().trim());
        o.setWorkMode(r.workMode());
        o.setType(r.type());
        o.setLevel(r.level());
        o.setDurationMonths(r.durationMonths());
        o.setStipendMad(r.stipendMad());
        o.setPositions(r.positions());
        o.setStartDate(r.startDate());
        o.setDeadline(r.deadline());
        o.setCategory(r.categoryId() == null ? null : categories.findById(r.categoryId())
                .orElseThrow(() -> new BadRequestException("unknown-category", "Unknown category.")));
        List<SkillRequirement> reqs = r.skills() == null ? List.of() : r.skills();
        Set<Long> ids = reqs.stream().map(SkillRequirement::skillId).collect(Collectors.toSet());
        var byId = skills.findAllById(ids).stream().collect(Collectors.toMap(Skill::getId, s -> s));
        if (byId.size() != ids.size()) throw new BadRequestException("unknown-skill", "One or more skills are unknown.");
        List<OfferSkill> newSkills = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (SkillRequirement sr : reqs) {
            if (seen.add(sr.skillId())) newSkills.add(new OfferSkill(o, byId.get(sr.skillId()), sr.required()));
        }
        // keep existing rows when unchanged to respect the (offer, skill) unique constraint during flush
        o.getSkills().removeIf(existing -> !ids.contains(existing.getSkill().getId()));
        for (OfferSkill ns : newSkills) {
            var existing = o.getSkills().stream().filter(e -> e.getSkill().getId().equals(ns.getSkill().getId())).findFirst();
            if (existing.isPresent()) existing.get().setRequired(ns.isRequired());
            else o.getSkills().add(ns);
        }
    }

    private RecruiterOffer toRecruiterOffer(InternshipOffer o, long count, long fresh) {
        Set<OfferStatus> allowed = o.getStatus().allowedTargets();
        return new RecruiterOffer(OfferDetail.from(o, LocalDate.now(clock)), count, fresh, allowed, o.getModerationNote(), o.getUpdatedAt());
    }
}
