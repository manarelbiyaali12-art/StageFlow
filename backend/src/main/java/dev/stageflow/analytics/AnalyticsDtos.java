package dev.stageflow.analytics;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import dev.stageflow.application.ApplicationDtos.StudentApplication;
import dev.stageflow.interview.InterviewDtos.InterviewDto;
import dev.stageflow.matching.MatchingService.Recommendation;

public final class AnalyticsDtos {

    private AnalyticsDtos() { }

    public record WeekPoint(LocalDate weekStart, long value) { }

    public record ActivityItem(String title, String detail, String status, Instant at, String link) { }

    public record StudentDashboard(String firstName, int profileCompleteness, long totalApplications,
                                   Map<String, Long> byStatus, double responseRate, long upcomingInterviews,
                                   List<WeekPoint> applicationsPerWeek, List<ActivityItem> recentActivity,
                                   List<InterviewDto> nextInterviews, List<Recommendation> recommendations,
                                   List<StudentApplication> latestApplications, long savedOffers) { }

    public record FunnelStage(String key, String label, long count) { }

    public record OfferPerformance(Long offerId, String title, String status, int views, long applications,
                                   long shortlisted, long accepted, double conversionRate) { }

    public record RecruiterDashboard(String companyName, boolean companyVerified, Map<String, Long> offersByStatus,
                                     long totalApplications, long newApplicationsThisWeek, Map<String, Long> byStatus,
                                     long upcomingInterviews, Double avgHoursToFirstResponse, double shortlistRate,
                                     double acceptanceRate, List<FunnelStage> funnel, List<WeekPoint> applicationsPerWeek,
                                     List<OfferPerformance> offers, List<ActivityItem> recentActivity,
                                     List<Map.Entry<String, Long>> topRequestedSkills) { }

    public record AdminDashboard(long users, long students, long recruiters, long companies, long verifiedCompanies,
                                 long offers, long openOffers, long applications, long applicationsLast30Days,
                                 long openReports, Map<String, Long> offersByStatus, List<WeekPoint> signupsPerWeek,
                                 List<WeekPoint> applicationsPerWeek, List<ActivityItem> recentAudit) { }

    public record PublicStats(long openOffers, long companies, long students, long applications, List<Map.Entry<String, Long>> topCities) { }

    public record Meta(boolean demoMode, String version) { }
}
