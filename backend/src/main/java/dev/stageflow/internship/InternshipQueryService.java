package dev.stageflow.internship;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import dev.stageflow.internship.OfferDtos.OfferCard;
import dev.stageflow.internship.OfferDtos.OfferDetail;
import dev.stageflow.internship.OfferSpecifications.SearchCriteria;
import dev.stageflow.shared.exception.NotFoundException;
import dev.stageflow.shared.web.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InternshipQueryService {

    private final InternshipOfferRepository repository;
    private final Clock clock;

    public InternshipQueryService(InternshipOfferRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<OfferCard> search(SearchCriteria criteria, String sort, int page, int size) {
        Sort s = switch (sort == null ? "recent" : sort) {
            case "deadline" -> Sort.by("deadline").ascending();
            case "stipend" -> Sort.by(Sort.Order.desc("stipendMad").nullsLast());
            case "duration" -> Sort.by("durationMonths").ascending();
            default -> Sort.by("publishedAt").descending();
        };
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), s.and(Sort.by("id").descending()));
        return PageResponse.of(repository.findAll(OfferSpecifications.openOffers(criteria, LocalDate.now(clock)), pageable), OfferCard::from);
    }

    /** Public detail: drafts and archived offers are invisible to the public (404, not 403). */
    @Transactional
    public OfferDetail detail(Long id) {
        InternshipOffer o = repository.findWithCompanyById(id).orElseThrow(() -> new NotFoundException("Offer not found."));
        if (!o.isPubliclyVisible()) {
            throw new NotFoundException("Offer not found.");
        }
        repository.incrementViews(id);
        return OfferDetail.from(o, LocalDate.now(clock));
    }

    /** Public translation source; does not count as an extra view. */
    @Transactional(readOnly = true)
    public OfferDetail translationSource(Long id) {
        InternshipOffer o = repository.findWithCompanyById(id).filter(InternshipOffer::isPubliclyVisible)
                .orElseThrow(() -> new NotFoundException("Offer not found."));
        return OfferDetail.from(o, LocalDate.now(clock));
    }

    /** "Similar offers": same category first, then shared skills — open offers only. */
    @Transactional(readOnly = true)
    public List<OfferCard> similar(Long id, int limit) {
        InternshipOffer base = repository.findWithCompanyById(id).filter(InternshipOffer::isPubliclyVisible)
                .orElseThrow(() -> new NotFoundException("Offer not found."));
        var skillIds = base.getSkills().stream().map(s -> s.getSkill().getId()).toList();
        return repository.findOpen(LocalDate.now(clock), PageRequest.of(0, 200)).stream()
                .filter(o -> !o.getId().equals(id))
                .map(o -> {
                    long shared = o.getSkills().stream().filter(s -> skillIds.contains(s.getSkill().getId())).count();
                    boolean sameCat = base.getCategory() != null && o.getCategory() != null && base.getCategory().getId().equals(o.getCategory().getId());
                    return java.util.Map.entry(o, shared * 2 + (sameCat ? 3 : 0));
                })
                .filter(e -> e.getValue() > 0)
                .sorted(java.util.Map.Entry.<InternshipOffer, Long>comparingByValue().reversed())
                .limit(limit).map(e -> OfferCard.from(e.getKey())).toList();
    }
}
