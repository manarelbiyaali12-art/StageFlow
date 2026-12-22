package dev.stageflow.privacy;

import java.util.Map;

import dev.stageflow.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Personal-data rights for the signed-in user (any role). Everything is scoped to the caller's id from the validated token. */
@Tag(name = "Privacy")
@RestController
@RequestMapping("/api/v1/account")
public class PrivacyController {

    public record DeletionRequest(@NotBlank @Size(max = 100) String password) { }

    private final DataExportService export;
    private final AccountErasureService erasure;

    public PrivacyController(DataExportService export, AccountErasureService erasure) {
        this.export = export;
        this.erasure = erasure;
    }

    @Operation(summary = "Download my personal data as JSON")
    @GetMapping(value = "/data-export", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> dataExport(@AuthenticationPrincipal AuthUser user) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("stageflow-my-data.json").build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(export.export(user.id(), user.role()));
    }

    @Operation(summary = "Is an account deletion scheduled?")
    @GetMapping("/deletion")
    public AccountErasureService.DeletionStatus deletionStatus(@AuthenticationPrincipal AuthUser user) {
        return erasure.status(user.id());
    }

    @Operation(summary = "Request deletion (password required). The account is anonymised after the grace period unless cancelled")
    @PostMapping("/deletion")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public AccountErasureService.DeletionStatus requestDeletion(@AuthenticationPrincipal AuthUser user,
                                                                @Valid @RequestBody DeletionRequest req, HttpServletRequest http) {
        return erasure.requestDeletion(user.id(), req.password(), http.getRemoteAddr());
    }

    @Operation(summary = "Cancel a pending deletion request")
    @DeleteMapping("/deletion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelDeletion(@AuthenticationPrincipal AuthUser user) {
        erasure.cancelDeletion(user.id());
    }
}
