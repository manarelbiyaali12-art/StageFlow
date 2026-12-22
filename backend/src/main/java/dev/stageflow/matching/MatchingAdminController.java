package dev.stageflow.matching;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin-only (SecurityConfig: /api/v1/admin/** requires ADMIN). */
@Tag(name = "Smart Match")
@RestController
@RequestMapping("/api/v1/admin/matching")
public class MatchingAdminController {

    private final MatchingEvaluationService evaluation;

    public MatchingAdminController(MatchingEvaluationService evaluation) {
        this.evaluation = evaluation;
    }

    @Operation(summary = "Does the match score agree with recruiters' shortlisting decisions? (real data only, no simulation)")
    @GetMapping("/evaluation")
    public MatchingEvaluationService.Evaluation evaluation() {
        return evaluation.evaluate();
    }
}
