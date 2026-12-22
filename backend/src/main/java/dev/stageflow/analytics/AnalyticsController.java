package dev.stageflow.analytics;

import dev.stageflow.analytics.AnalyticsDtos.*;
import dev.stageflow.security.AuthUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Analytics")
@RestController
@RequestMapping("/api/v1")
public class AnalyticsController {

    private final AnalyticsService service;
    private final boolean demoMode;

    public AnalyticsController(AnalyticsService service, @Value("${stageflow.demo.enabled:false}") boolean demoMode) {
        this.service = service;
        this.demoMode = demoMode;
    }

    @GetMapping("/me/dashboard")
    public StudentDashboard student(@AuthenticationPrincipal AuthUser user) {
        return service.student(user.id());
    }

    @GetMapping("/recruiter/dashboard")
    public RecruiterDashboard recruiter(@AuthenticationPrincipal AuthUser user) {
        return service.recruiter(user.id());
    }

    @GetMapping("/admin/dashboard")
    public AdminDashboard admin() {
        return service.admin();
    }

    @GetMapping("/stats/public")
    public PublicStats publicStats() {
        return service.publicStats();
    }

    /** Lets the UI display a clear "demo data" banner when the demo seed is active. */
    @GetMapping("/meta")
    public Meta meta() {
        return new Meta(demoMode, "1.0.0");
    }
}
