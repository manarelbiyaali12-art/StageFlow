package dev.stageflow.company;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

import dev.stageflow.company.CompanyDtos.*;
import dev.stageflow.internship.InternshipOfferRepository;
import dev.stageflow.internship.OfferDtos.OfferCard;
import dev.stageflow.internship.OfferStatus;
import dev.stageflow.shared.exception.NotFoundException;
import dev.stageflow.shared.web.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompanyService {

    private final CompanyRepository companies;
    private final CompanyMemberRepository members;
    private final InternshipOfferRepository offers;
    private final RecruiterContext recruiter;
    private final Clock clock;

    public CompanyService(CompanyRepository companies, CompanyMemberRepository members, InternshipOfferRepository offers,
                          RecruiterContext recruiter, Clock clock) {
        this.companies = companies;
        this.members = members;
        this.offers = offers;
        this.recruiter = recruiter;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<CompanyCard> directory(String q, int page, int size) {
        var result = companies.search(blank(q), null, PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 48)), Sort.by(Sort.Order.desc("verified"), Sort.Order.asc("name"), Sort.Order.asc("id"))));
        Map<Long, Long> counts = new HashMap<>();
        if (result.hasContent()) {
            List<Long> ids = result.getContent().stream().map(Company::getId).toList();
            for (Object[] row : offers.countOpenForCompanies(ids, LocalDate.now(clock))) {
                counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
            }
        }
        return PageResponse.of(result, c -> new CompanyCard(c.getId(), c.getName(), c.getSlug(), c.getSector(), c.getSizeRange(),
                c.getCity(), c.getTagline(), c.getBrandColor(), c.isVerified(), counts.getOrDefault(c.getId(), 0L)));
    }

    @Transactional(readOnly = true)
    public CompanyProfile publicProfile(String slug) {
        Company c = companies.findBySlug(slug).orElseThrow(() -> new NotFoundException("Company not found."));
        return toProfile(c);
    }

    @Transactional(readOnly = true)
    public CompanyProfile mine(Long userId) {
        return toProfile(recruiter.membership(userId).getCompany());
    }

    @Transactional
    public CompanyProfile update(Long userId, CompanyUpdateRequest r) {
        Company c = companies.findById(recruiter.owner(userId).getCompany().getId()).orElseThrow(); // OWNER only
        if (r.name() != null && !r.name().isBlank()) c.setName(r.name().trim());
        c.setSector(blank(r.sector()));
        c.setSizeRange(blank(r.sizeRange()));
        c.setWebsite(blank(r.website()));
        c.setCity(blank(r.city()));
        c.setTagline(blank(r.tagline()));
        c.setDescription(blank(r.description()));
        c.setCulture(blank(r.culture()));
        c.setBenefits(blank(r.benefits()));
        c.setLinkedinUrl(blank(r.linkedinUrl()));
        c.setBrandColor(blank(r.brandColor()));
        return toProfile(c);
    }

    private CompanyProfile toProfile(Company c) {
        LocalDate today = LocalDate.now(clock);
        List<OfferCard> open = offers.findByCompanyIdAndStatusOrderByPublishedAtDesc(c.getId(), OfferStatus.PUBLISHED).stream()
                .filter(o -> !o.getDeadline().isBefore(today)).map(OfferCard::from).toList();
        List<TeamMember> team = members.findByCompanyId(c.getId()).stream()
                .map(m -> new TeamMember(m.getUser().getId(), m.getUser().getFullName(), m.getJobTitle(), m.getMemberRole())).toList();
        return new CompanyProfile(c.getId(), c.getName(), c.getSlug(), c.getSector(), c.getSizeRange(), c.getWebsite(), c.getCity(),
                c.getTagline(), c.getDescription(), c.getCulture(), c.getBenefits(), c.getLinkedinUrl(), c.getBrandColor(),
                c.isVerified(), c.getCreatedAt(), open, team);
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
