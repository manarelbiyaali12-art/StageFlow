package dev.stageflow.company;

import dev.stageflow.company.CompanyDtos.*;
import dev.stageflow.security.AuthUser;
import dev.stageflow.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Companies")
@RestController
public class CompanyController {

    private final CompanyService service;

    public CompanyController(CompanyService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/companies")
    public PageResponse<CompanyCard> directory(@RequestParam(required = false) String q,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "24") int size) {
        return service.directory(q, page, size);
    }

    @GetMapping("/api/v1/companies/{slug}")
    public CompanyProfile profile(@PathVariable String slug) {
        return service.publicProfile(slug);
    }

    @GetMapping("/api/v1/recruiter/company")
    public CompanyProfile mine(@AuthenticationPrincipal AuthUser user) {
        return service.mine(user.id());
    }

    @PutMapping("/api/v1/recruiter/company")
    public CompanyProfile update(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody CompanyUpdateRequest req) {
        return service.update(user.id(), req);
    }
}
