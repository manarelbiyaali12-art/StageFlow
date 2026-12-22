package dev.stageflow.admin;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import dev.stageflow.admin.AdminDtos.*;
import dev.stageflow.application.ApplicationRepository;
import dev.stageflow.auth.SessionService;
import dev.stageflow.catalog.*;
import dev.stageflow.catalog.CatalogDtos.CategoryDto;
import dev.stageflow.catalog.CatalogDtos.SkillDto;
import dev.stageflow.company.Company;
import dev.stageflow.company.CompanyMemberRepository;
import dev.stageflow.company.CompanyRepository;
import dev.stageflow.internship.InternshipOffer;
import dev.stageflow.internship.InternshipOfferRepository;
import dev.stageflow.internship.OfferStatus;
import dev.stageflow.notification.NotificationService;
import dev.stageflow.notification.NotificationType;
import dev.stageflow.shared.exception.BusinessRuleException;
import dev.stageflow.shared.exception.ConflictException;
import dev.stageflow.shared.exception.NotFoundException;
import dev.stageflow.shared.util.Slugs;
import dev.stageflow.shared.web.PageResponse;
import dev.stageflow.user.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moderation & platform administration. Admins can suspend accounts, verify companies and
 * pause/archive offers — but they never change application decisions (that's the recruiter's job).
 */
@Service
public class AdminService {

    private final UserRepository users;
    private final SessionService sessions;
    private final CompanyRepository companies;
    private final CompanyMemberRepository members;
    private final InternshipOfferRepository offers;
    private final ApplicationRepository applications;
    private final ReportRepository reports;
    private final AuditLogRepository auditLogs;
    private final AuditService audit;
    private final SkillRepository skills;
    private final CategoryRepository categories;
    private final NotificationService notifications;
    private final org.springframework.context.ApplicationEventPublisher events;

    public AdminService(UserRepository users, SessionService sessions, CompanyRepository companies,
                        CompanyMemberRepository members, InternshipOfferRepository offers, ApplicationRepository applications,
                        ReportRepository reports, AuditLogRepository auditLogs, AuditService audit, SkillRepository skills,
                        CategoryRepository categories, NotificationService notifications, org.springframework.context.ApplicationEventPublisher events) {
        this.users = users;
        this.sessions = sessions;
        this.companies = companies;
        this.members = members;
        this.offers = offers;
        this.applications = applications;
        this.reports = reports;
        this.auditLogs = auditLogs;
        this.audit = audit;
        this.skills = skills;
        this.categories = categories;
        this.notifications = notifications;
        this.events = events;
    }

    // ----------------------------- users ------------------------------------

    @Transactional(readOnly = true)
    public PageResponse<UserSummary> users(String q, Role role, UserStatus status, int page, int size) {
        return PageResponse.of(users.search(q == null || q.isBlank() ? null : q.trim(), role, status,
                PageRequest.of(page, Math.min(size, 100), Sort.by("createdAt").descending())), UserSummary::from);
    }

    @Transactional
    public UserSummary suspend(Long adminId, Long userId, String reason) {
        if (adminId.equals(userId)) throw new BusinessRuleException("self-suspend", "You cannot suspend your own account.");
        User u = users.findById(userId).orElseThrow(() -> new NotFoundException("User not found."));
        if (u.getRole() == Role.ADMIN) throw new BusinessRuleException("admin-protected", "Administrators cannot be suspended here.");
        u.setStatus(UserStatus.SUSPENDED);
        sessions.revokeAll(u.getId(), dev.stageflow.auth.RevokeReason.ADMIN); // refresh AND access tokens end immediately
        audit.log(adminId, "USER_SUSPENDED", "USER", u.getId(), reason);
        return UserSummary.from(u);
    }

    @Transactional
    public UserSummary reactivate(Long adminId, Long userId) {
        User u = users.findById(userId).orElseThrow(() -> new NotFoundException("User not found."));
        u.setStatus(UserStatus.ACTIVE);
        audit.log(adminId, "USER_REACTIVATED", "USER", u.getId(), null);
        return UserSummary.from(u);
    }

    // ---------------------------- companies ---------------------------------

    @Transactional(readOnly = true)
    public List<AdminCompany> companies() {
        Map<Long, Long> offerCounts = offers.findAll().stream().collect(Collectors.groupingBy(o -> o.getCompany().getId(), Collectors.counting()));
        return companies.findAll(Sort.by(Sort.Order.asc("verified"), Sort.Order.desc("createdAt"))).stream()
                .map(c -> new AdminCompany(c.getId(), c.getName(), c.getSlug(), c.getSector(), c.getCity(), c.isVerified(),
                        c.getCreatedAt(), members.findByCompanyId(c.getId()).size(), offerCounts.getOrDefault(c.getId(), 0L))).toList();
    }

    @Transactional
    public void verifyCompany(Long adminId, Long companyId) {
        Company c = companies.findById(companyId).orElseThrow(() -> new NotFoundException("Company not found."));
        c.verify();
        members.findByCompanyId(companyId).forEach(m -> notifications.notify(m.getUser(), NotificationType.COMPANY_VERIFIED,
                "Your company is verified", c.getName() + " now displays a verified badge.", "/recruiter/company"));
        audit.log(adminId, "COMPANY_VERIFIED", "COMPANY", companyId, c.getName());
    }

    // ------------------------------ offers ----------------------------------

    @Transactional(readOnly = true)
    public List<AdminOffer> offers() {
        Map<Long, Long> openReports = reports.findAllByOrderByCreatedAtDesc().stream().filter(r -> "OPEN".equals(r.getStatus()))
                .collect(Collectors.groupingBy(r -> r.getOffer().getId(), Collectors.counting()));
        return offers.findAll(Sort.by("updatedAt").descending()).stream()
                .map(o -> new AdminOffer(o.getId(), o.getTitle(), o.getCompany().getName(), o.getStatus().name(), o.getModerationNote(),
                        o.getPublishedAt(), applications.countByOfferId(o.getId()), openReports.getOrDefault(o.getId(), 0L))).toList();
    }

    @Transactional
    public void moderateOffer(Long adminId, Long offerId, ModerationRequest r) {
        InternshipOffer o = offers.findWithCompanyById(offerId).orElseThrow(() -> new NotFoundException("Offer not found."));
        OfferStatus target = "PAUSE".equals(r.action()) ? OfferStatus.PAUSED : OfferStatus.ARCHIVED;
        o.moderate(target, r.reason());
        events.publishEvent(new dev.stageflow.internship.OfferChanged());
        members.findByCompanyId(o.getCompany().getId()).forEach(m -> notifications.notify(m.getUser(), NotificationType.OFFER_MODERATED,
                "An offer was moderated", o.getTitle() + ": " + r.reason(), "/recruiter/offers/" + o.getId()));
        audit.log(adminId, "OFFER_MODERATED", "OFFER", offerId, r.action() + ": " + r.reason());
    }

    // ------------------------------ reports ---------------------------------

    @Transactional
    public void report(Long reporterId, Long offerId, ReportRequest r) {
        InternshipOffer o = offers.findById(offerId).filter(InternshipOffer::isPubliclyVisible)
                .orElseThrow(() -> new NotFoundException("Offer not found."));
        if (reports.existsByReporterIdAndOfferIdAndStatus(reporterId, offerId, "OPEN")) {
            throw new ConflictException("already-reported", "You have already reported this offer.");
        }
        reports.save(new Report(users.getReferenceById(reporterId), o, r.reason(), r.details()));
    }

    @Transactional(readOnly = true)
    public List<ReportDto> reports() {
        return reports.findAllByOrderByCreatedAtDesc().stream().map(ReportDto::from).toList();
    }

    @Transactional
    public void resolveReport(Long adminId, Long reportId, ResolveReportRequest r) {
        Report rep = reports.findById(reportId).orElseThrow(() -> new NotFoundException("Report not found."));
        rep.resolve(users.getReferenceById(adminId), r.status(), r.resolution());
        audit.log(adminId, "REPORT_" + r.status(), "REPORT", reportId, r.resolution());
    }

    // ------------------------------ catalog ---------------------------------

    @Transactional
    public SkillDto addSkill(Long adminId, SkillRequest r) {
        if (skills.existsByNameIgnoreCase(r.name().trim())) throw new ConflictException("skill-exists", "This skill already exists.");
        Skill s = skills.save(new Skill(r.name().trim(), Slugs.slugify(r.name()), r.family()));
        audit.log(adminId, "SKILL_CREATED", "SKILL", s.getId(), s.getName());
        return SkillDto.from(s);
    }

    @Transactional
    public CategoryDto addCategory(Long adminId, CategoryRequest r) {
        if (categories.existsByNameIgnoreCase(r.name().trim())) throw new ConflictException("category-exists", "This category already exists.");
        Category c = categories.save(new Category(r.name().trim(), Slugs.slugify(r.name())));
        audit.log(adminId, "CATEGORY_CREATED", "CATEGORY", c.getId(), c.getName());
        return CategoryDto.from(c);
    }

    // ------------------------------- audit ----------------------------------

    @Transactional(readOnly = true)
    public PageResponse<AuditDto> audit(int page, int size) {
        var logs = auditLogs.findAllByOrderByCreatedAtDesc(PageRequest.of(page, Math.min(size, 100)));
        var ids = logs.getContent().stream().map(AuditLog::getActorId).filter(java.util.Objects::nonNull).distinct().toList();
        Map<Long, String> emails = users.findAllById(ids).stream().collect(Collectors.toMap(User::getId, User::getEmail));
        Function<AuditLog, AuditDto> map = l -> new AuditDto(l.getId(), l.getActorId(), emails.get(l.getActorId()), l.getAction(),
                l.getTargetType(), l.getTargetId(), l.getDetails(), l.getCreatedAt());
        return PageResponse.of(logs, map);
    }
}
