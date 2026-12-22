package dev.stageflow.matching;

import java.util.List;

import dev.stageflow.matching.MatchingService.Recommendation;
import dev.stageflow.matching.MatchingService.SkillGapReport;
import dev.stageflow.security.AuthUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Smart Match")
@RestController
@RequestMapping("/api/v1/me")
public class MatchingController {

    private final MatchingService service;

    public MatchingController(MatchingService service) {
        this.service = service;
    }

    @GetMapping("/matches/{offerId}")
    public MatchResult match(@AuthenticationPrincipal AuthUser user, @PathVariable Long offerId) {
        return service.matchForOffer(user.id(), offerId);
    }

    @GetMapping("/recommendations")
    public List<Recommendation> recommendations(@AuthenticationPrincipal AuthUser user,
                                                @RequestParam(defaultValue = "6") int limit) {
        return service.recommendations(user.id(), Math.min(limit, 20));
    }

    @GetMapping("/skill-gap")
    public SkillGapReport skillGap(@AuthenticationPrincipal AuthUser user) {
        return service.skillGap(user.id());
    }
}
