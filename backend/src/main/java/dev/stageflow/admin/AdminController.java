package dev.stageflow.admin;

import java.util.List;

import dev.stageflow.admin.AdminDtos.*;
import dev.stageflow.catalog.CatalogDtos.CategoryDto;
import dev.stageflow.catalog.CatalogDtos.SkillDto;
import dev.stageflow.security.AuthUser;
import dev.stageflow.shared.web.PageResponse;
import dev.stageflow.user.Role;
import dev.stageflow.user.UserStatus;
import dev.stageflow.user.UserSummary;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Administration")
@RestController
@RequestMapping("/api/v1")
public class AdminController {

    private final AdminService service;

    public AdminController(AdminService service) {
        this.service = service;
    }

    /** Any authenticated user (student or recruiter) can flag a suspicious offer. */
    @PostMapping("/internships/{offerId}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public void report(@AuthenticationPrincipal AuthUser user, @PathVariable Long offerId, @Valid @RequestBody ReportRequest req) {
        service.report(user.id(), offerId, req);
    }

    @GetMapping("/admin/users")
    public PageResponse<UserSummary> users(@RequestParam(required = false) String q, @RequestParam(required = false) Role role,
                                           @RequestParam(required = false) UserStatus status,
                                           @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return service.users(q, role, status, page, size);
    }

    @PostMapping("/admin/users/{id}/suspend")
    public UserSummary suspend(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id, @Valid @RequestBody(required = false) ReasonRequest req) {
        return service.suspend(admin.id(), id, req == null ? null : req.reason());
    }

    @PostMapping("/admin/users/{id}/reactivate")
    public UserSummary reactivate(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id) {
        return service.reactivate(admin.id(), id);
    }

    @GetMapping("/admin/companies")
    public List<AdminCompany> companies() {
        return service.companies();
    }

    @PostMapping("/admin/companies/{id}/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verify(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id) {
        service.verifyCompany(admin.id(), id);
    }

    @GetMapping("/admin/offers")
    public List<AdminOffer> offers() {
        return service.offers();
    }

    @PostMapping("/admin/offers/{id}/moderate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void moderate(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id, @Valid @RequestBody ModerationRequest req) {
        service.moderateOffer(admin.id(), id, req);
    }

    @GetMapping("/admin/reports")
    public List<ReportDto> reports() {
        return service.reports();
    }

    @PostMapping("/admin/reports/{id}/resolve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resolve(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id, @Valid @RequestBody ResolveReportRequest req) {
        service.resolveReport(admin.id(), id, req);
    }

    @PostMapping("/admin/skills")
    @ResponseStatus(HttpStatus.CREATED)
    public SkillDto addSkill(@AuthenticationPrincipal AuthUser admin, @Valid @RequestBody SkillRequest req) {
        return service.addSkill(admin.id(), req);
    }

    @PostMapping("/admin/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryDto addCategory(@AuthenticationPrincipal AuthUser admin, @Valid @RequestBody CategoryRequest req) {
        return service.addCategory(admin.id(), req);
    }

    @GetMapping("/admin/audit-logs")
    public PageResponse<AuditDto> audit(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "30") int size) {
        return service.audit(page, size);
    }
}
