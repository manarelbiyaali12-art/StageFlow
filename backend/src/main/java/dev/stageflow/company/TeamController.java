package dev.stageflow.company;

import dev.stageflow.company.InvitationService.*;
import dev.stageflow.security.AuthUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Recruiting team")
@RestController
public class TeamController {

    public record RoleRequest(@NotNull CompanyMember.MemberRole role) { }

    public record AcceptRequest(@NotNull String token) { }

    private final InvitationService service;

    public TeamController(InvitationService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/recruiter/team")
    public TeamDto team(@AuthenticationPrincipal AuthUser user) {
        return service.team(user.id());
    }

    @PostMapping("/api/v1/recruiter/team/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public InvitationDto invite(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody InviteRequest req) {
        return service.invite(user.id(), req);
    }

    @DeleteMapping("/api/v1/recruiter/team/invitations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        service.revoke(user.id(), id);
    }

    @PatchMapping("/api/v1/recruiter/team/members/{id}")
    public MemberDto changeRole(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @Valid @RequestBody RoleRequest req) {
        return service.changeRole(user.id(), id, req.role());
    }

    @DeleteMapping("/api/v1/recruiter/team/members/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        service.removeMember(user.id(), id);
    }

    /** Public: lets the invitation page show the company name before login/registration. */
    @GetMapping("/api/v1/invitations/preview")
    public InvitationPreview preview(@RequestParam String token) {
        return service.preview(token);
    }

    /** A logged-in recruiter without company accepts. */
    @PostMapping("/api/v1/invitations/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accept(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody AcceptRequest req) {
        service.acceptForExistingUser(req.token(), user.id());
    }
}
