package dev.stageflow.analytics;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import dev.stageflow.admin.AuditLogRepository;
import dev.stageflow.admin.ReportRepository;
import dev.stageflow.analytics.AnalyticsDtos.*;
import dev.stageflow.application.*;
import dev.stageflow.company.CompanyMember;
import dev.stageflow.company.CompanyRepository;
import dev.stageflow.company.RecruiterContext;
import dev.stageflow.favorite.FavoriteRepository;
import dev.stageflow.interview.InterviewDtos.InterviewDto;
import dev.stageflow.interview.InterviewRepository;
import dev.stageflow.interview.InterviewStatus;
import dev.stageflow.internship.InternshipOffer;
import dev.stageflow.internship.InternshipOfferRepository;
import dev.stageflow.internship.OfferStatus;
import dev.stageflow.matching.MatchingService;
import dev.stageflow.student.StudentProfileService;
import dev.stageflow.student.StudentProfile;
import dev.stageflow.student.StudentProfileLoader;
import dev.stageflow.user.Role;
import dev.stageflow.user.User;
import dev.stageflow.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * All dashboard numbers are computed from real rows — nothing is hard-coded.
 * Aggregations happen in Java for readability; at larger scale they would move to SQL GROUP BY queries.
 */
@Service
public class AnalyticsService {

    private static final int WEEKS = 8;

    private final ApplicationRepository applications;
    private final ApplicationStatusHistoryRepository history;
    private final InterviewRepository interviews;
    private final InternshipOfferRepository offers;
    private final FavoriteRepository favorites;
    private final StudentProfileLoader profiles;
    private final StudentProfileService profileService;
    private final MatchingService matching;
    private final RecruiterContext recruiter;
    private final UserRepository users;
    private final CompanyRepository companies;
    private final ReportRepository reports;
    private final AuditLogRepository audit;
    private final ApplicationViews views;
    private final Clock clock;

    public AnalyticsService(ApplicationRepository applications, ApplicationStatusHistoryRepository history,
                            InterviewRepository interviews, InternshipOfferRepository offers, FavoriteRepository favorites,
                            StudentProfileLoader profiles, StudentProfileService profileService, MatchingService matching,
                            RecruiterContext recruiter, UserRepository users, CompanyRepository companies,
                            ReportRepository reports, AuditLogRepository audit, ApplicationViews views, Clock clock) {
        this.applications = applications;
        this.history = history;
        this.interviews = interviews;
        this.offers = offers;
        this.favorites = favorites;
        this.profiles = profiles;
        this.profileService = profileService;
        this.matching = matching;
        this.recruiter = recruiter;
        this.users = users;
        this.companies = companies;
        this.reports = reports;
        this.audit = audit;
        this.views = views;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public StudentDashboard student(Long userId) {
        StudentProfile p = profiles.basic(userId);
        List<Application> apps = applications.findByStudentIdOrderByUpdatedAtDesc(p.getId());
        Map<String, Long> byStatus = countBy(apps, a -> a.getStatus().name());
        long answered = apps.stream().filter(a -> a.getStatus() != ApplicationStatus.SUBMITTED && a.getStatus() != ApplicationStatus.WITHDRAWN).count();
        long eligible = apps.stream().filter(a -> a.getStatus() != ApplicationStatus.WITHDRAWN).count();
        Instant now = Instant.now(clock);
        List<InterviewDto> next = interviews.findForStudent(p.getId()).stream()
                .filter(i -> i.getStatus().isActive() && i.getScheduledAt().isAfter(now)).limit(3)
                .map(i -> InterviewDto.of(i, false)).toList();
        List<ActivityItem> activity = history.recentForStudent(p.getId(), PageRequest.of(0, 8)).stream()
                .map(h -> new ActivityItem(h.getApplication().getOffer().getTitle(),
                        h.getApplication().getOffer().getCompany().getName(), h.getToStatus().name(), h.getChangedAt(),
                        "/student/applications/" + h.getApplication().getId())).toList();
        return new StudentDashboard(p.getUser().getFullName().split(" ")[0], profileService.get(userId).completeness(), apps.size(), byStatus,
                eligible == 0 ? 0 : round1(100.0 * answered / eligible), next.size(),
                weekly(apps.stream().map(Application::getSubmittedAt).toList()), activity, next,
                matching.recommendations(userId, 3), apps.stream().limit(5).map(views::studentRow).toList(),
                favorites.findOfferIds(p.getId()).size());
    }

    @Transactional(readOnly = true)
    public RecruiterDashboard recruiter(Long userId) {
        CompanyMember m = recruiter.membership(userId);
        Long companyId = m.getCompany().getId();
        List<InternshipOffer> companyOffers = offers.findByCompanyIdOrderByUpdatedAtDesc(companyId);
        List<Application> apps = applications.findByCompany(companyId);
        List<ApplicationStatusHistory> hist = history.allForCompany(companyId);
        Instant now = Instant.now(clock);

        Map<Long, Set<ApplicationStatus>> reached = new HashMap<>();
        Map<Long, Instant> firstResponse = new HashMap<>();
        for (ApplicationStatusHistory h : hist) {
            Long appId = h.getApplication().getId();
            reached.computeIfAbsent(appId, k -> EnumSet.noneOf(ApplicationStatus.class)).add(h.getToStatus());
            if (h.getToStatus() != ApplicationStatus.SUBMITTED && h.getToStatus() != ApplicationStatus.WITHDRAWN) {
                firstResponse.merge(appId, h.getChangedAt(), (a, b) -> a.isBefore(b) ? a : b);
            }
        }
        long total = apps.size();
        long reviewed = apps.stream().filter(a -> firstResponse.containsKey(a.getId())).count();
        long shortlisted = apps.stream().filter(a -> reachedAny(reached, a, ApplicationStatus.SHORTLISTED, ApplicationStatus.INTERVIEW_SCHEDULED, ApplicationStatus.ACCEPTED)).count();
        long interviewed = apps.stream().filter(a -> reachedAny(reached, a, ApplicationStatus.INTERVIEW_SCHEDULED)).count();
        long accepted = apps.stream().filter(a -> a.getStatus() == ApplicationStatus.ACCEPTED).count();
        List<FunnelStage> funnel = List.of(new FunnelStage("applied", "Applied", total), new FunnelStage("reviewed", "Reviewed", reviewed),
                new FunnelStage("shortlisted", "Shortlisted", shortlisted), new FunnelStage("interview", "Interview", interviewed),
                new FunnelStage("accepted", "Hired", accepted));

        Double avgHours = apps.stream().filter(a -> firstResponse.containsKey(a.getId()))
                .mapToLong(a -> Duration.between(a.getSubmittedAt(), firstResponse.get(a.getId())).toMinutes())
                .average().stream().mapToObj(min -> round1(min / 60.0)).findFirst().orElse(null);

        List<OfferPerformance> perf = companyOffers.stream().map(o -> {
            List<Application> oa = apps.stream().filter(a -> a.getOffer().getId().equals(o.getId())).toList();
            long sl = oa.stream().filter(a -> reachedAny(reached, a, ApplicationStatus.SHORTLISTED, ApplicationStatus.INTERVIEW_SCHEDULED, ApplicationStatus.ACCEPTED)).count();
            long ac = oa.stream().filter(a -> a.getStatus() == ApplicationStatus.ACCEPTED).count();
            return new OfferPerformance(o.getId(), o.getTitle(), o.getStatus().name(), o.getViewCount(), oa.size(), sl, ac,
                    o.getViewCount() == 0 ? 0 : round1(100.0 * oa.size() / o.getViewCount()));
        }).toList();

        List<ActivityItem> activity = history.recentForCompany(companyId, PageRequest.of(0, 8)).stream()
                .map(h -> new ActivityItem(h.getApplication().getStudent().getUser().getFullName(), h.getApplication().getOffer().getTitle(),
                        h.getToStatus().name(), h.getChangedAt(), "/recruiter/offers/" + h.getApplication().getOffer().getId() + "/pipeline")).toList();

        Map<String, Long> skillDemand = companyOffers.stream().flatMap(o -> o.getSkills().stream())
                .collect(Collectors.groupingBy(s -> s.getSkill().getName(), Collectors.counting()));
        List<Map.Entry<String, Long>> topSkills = skillDemand.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(8).map(e -> Map.entry(e.getKey(), e.getValue())).toList();

        Map<String, Long> offersByStatus = new LinkedHashMap<>();
        for (OfferStatus s : OfferStatus.values()) offersByStatus.put(s.name(), companyOffers.stream().filter(o -> o.getStatus() == s).count());

        return new RecruiterDashboard(m.getCompany().getName(), m.getCompany().isVerified(), offersByStatus, total,
                apps.stream().filter(a -> a.getSubmittedAt().isAfter(now.minus(7, ChronoUnit.DAYS))).count(),
                countBy(apps, a -> a.getStatus().name()), interviews.countUpcomingForCompany(companyId, now), avgHours,
                total == 0 ? 0 : round1(100.0 * shortlisted / total), total == 0 ? 0 : round1(100.0 * accepted / total),
                funnel, weekly(apps.stream().map(Application::getSubmittedAt).toList()), perf, activity, topSkills);
    }

    /** v1.1: aggregate queries only (v1.0 loaded every user and application into memory). */
    @Transactional(readOnly = true)
    public AdminDashboard admin() {
        LocalDate today = LocalDate.now(clock);
        Instant now = Instant.now(clock);
        Instant since = now.minus(WEEKS * 7L + 7, ChronoUnit.DAYS);
        Map<String, Long> offersByStatus = new LinkedHashMap<>();
        for (OfferStatus s : OfferStatus.values()) offersByStatus.put(s.name(), offers.countByStatus(s));
        List<ActivityItem> recent = audit.findAllByOrderByCreatedAtDesc(PageRequest.of(0, 10)).stream()
                .map(l -> new ActivityItem(l.getAction(), l.getDetails(), l.getTargetType(), l.getCreatedAt(), null)).toList();
        long students = users.countByRole(Role.STUDENT), recruiters = users.countByRole(Role.RECRUITER);
        return new AdminDashboard(users.count(), students, recruiters, companies.count(), companies.countByVerifiedTrue(),
                offers.count(), offers.countOpen(today), applications.count(),
                applications.countBySubmittedAtAfter(now.minus(30, ChronoUnit.DAYS)),
                reports.countByStatus("OPEN"), offersByStatus, weekly(users.createdSince(since)),
                weekly(applications.submittedSince(since)), recent);
    }

    @Transactional(readOnly = true)
    public PublicStats publicStats() {
        LocalDate today = LocalDate.now(clock);
        List<Map.Entry<String, Long>> cities = offers.countOpenByCity(today).stream().limit(6)
                .map(r -> Map.entry((String) r[0], (Long) r[1])).toList();
        return new PublicStats(offers.countOpen(today), companies.count(), users.countByRole(Role.STUDENT), applications.count(), cities);
    }

    // -------------------------------------------------------------------------

    private List<WeekPoint> weekly(List<Instant> instants) {
        LocalDate thisMonday = LocalDate.now(clock).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        Map<LocalDate, Long> buckets = new LinkedHashMap<>();
        for (int i = WEEKS - 1; i >= 0; i--) buckets.put(thisMonday.minusWeeks(i), 0L);
        for (Instant t : instants) {
            if (t == null) continue;
            LocalDate monday = t.atZone(ZoneOffset.UTC).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            buckets.computeIfPresent(monday, (k, v) -> v + 1);
        }
        return buckets.entrySet().stream().map(e -> new WeekPoint(e.getKey(), e.getValue())).toList();
    }

    private static <T> Map<String, Long> countBy(List<T> list, Function<T, String> key) {
        Map<String, Long> m = new LinkedHashMap<>();
        for (ApplicationStatus s : ApplicationStatus.values()) m.put(s.name(), 0L);
        list.forEach(x -> m.merge(key.apply(x), 1L, Long::sum));
        return m;
    }

    private static boolean reachedAny(Map<Long, Set<ApplicationStatus>> reached, Application a, ApplicationStatus... statuses) {
        Set<ApplicationStatus> r = reached.getOrDefault(a.getId(), Set.of());
        for (ApplicationStatus s : statuses) if (r.contains(s) || a.getStatus() == s) return true;
        return false;
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    @SuppressWarnings("unused")
    private static boolean active(InterviewStatus s) { return s.isActive(); }
}
