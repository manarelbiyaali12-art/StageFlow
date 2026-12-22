package dev.stageflow.internship;

import java.util.List;

import dev.stageflow.internship.OfferDtos.*;
import dev.stageflow.internship.OfferSpecifications.SearchCriteria;
import dev.stageflow.security.AuthUser;
import dev.stageflow.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Internships")
@RestController
public class InternshipController {

    private final InternshipQueryService query;
    private final RecruiterOfferService recruiterOffers;

    public InternshipController(InternshipQueryService query, RecruiterOfferService recruiterOffers) {
        this.query = query;
        this.recruiterOffers = recruiterOffers;
    }

    // ---------------- public ----------------

    @Operation(summary = "Search open internships (server-side filters, sort and pagination)")
    @GetMapping("/api/v1/internships")
    public PageResponse<OfferCard> search(@RequestParam(required = false) String q,
                                          @RequestParam(required = false) String city,
                                          @RequestParam(required = false) WorkMode workMode,
                                          @RequestParam(required = false) InternshipType type,
                                          @RequestParam(required = false) RequiredLevel level,
                                          @RequestParam(required = false) Long categoryId,
                                          @RequestParam(required = false) Long skillId,
                                          @RequestParam(required = false) Boolean paid,
                                          @RequestParam(required = false) Integer maxDuration,
                                          @RequestParam(required = false) Integer postedWithinDays,
                                          @RequestParam(required = false) Long companyId,
                                          @RequestParam(defaultValue = "recent") String sort,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "12") int size) {
        return query.search(new SearchCriteria(q, city, workMode, type, level, categoryId, skillId, paid, maxDuration,
                postedWithinDays, companyId), sort, page, size);
    }

    @GetMapping("/api/v1/internships/{id}")
    public OfferDetail detail(@PathVariable Long id) {
        return query.detail(id);
    }

    @GetMapping("/api/v1/internships/{id}/similar")
    public List<OfferCard> similar(@PathVariable Long id) {
        return query.similar(id, 4);
    }

    // ---------------- recruiter ----------------

    @GetMapping("/api/v1/recruiter/offers")
    public List<RecruiterOffer> mine(@AuthenticationPrincipal AuthUser user) {
        return recruiterOffers.list(user.id());
    }

    @GetMapping("/api/v1/recruiter/offers/{id}")
    public RecruiterOffer one(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return recruiterOffers.get(user.id(), id);
    }

    @PostMapping("/api/v1/recruiter/offers")
    @ResponseStatus(HttpStatus.CREATED)
    public RecruiterOffer create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody OfferUpsertRequest req) {
        return recruiterOffers.create(user.id(), req);
    }

    @PutMapping("/api/v1/recruiter/offers/{id}")
    public RecruiterOffer update(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @Valid @RequestBody OfferUpsertRequest req) {
        return recruiterOffers.update(user.id(), id, req);
    }

    @PostMapping("/api/v1/recruiter/offers/{id}/transition")
    public RecruiterOffer transition(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @Valid @RequestBody TransitionRequest req) {
        return recruiterOffers.transition(user.id(), id, req.target());
    }

    @PostMapping("/api/v1/recruiter/offers/{id}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    public RecruiterOffer duplicate(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return recruiterOffers.duplicate(user.id(), id);
    }
}
