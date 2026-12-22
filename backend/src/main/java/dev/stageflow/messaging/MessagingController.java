package dev.stageflow.messaging;

import java.util.List;

import dev.stageflow.messaging.MessagingService.*;
import dev.stageflow.security.AuthUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Messaging")
@RestController
@RequestMapping("/api/v1")
public class MessagingController {

    public record SendRequest(@NotBlank @Size(max = 4000) String body) { }

    private final MessagingService service;

    public MessagingController(MessagingService service) {
        this.service = service;
    }

    @GetMapping("/conversations")
    public List<ConversationSummary> list(@AuthenticationPrincipal AuthUser user) {
        return service.list(user);
    }

    @PostMapping("/applications/{applicationId}/conversation")
    public ConversationSummary open(@AuthenticationPrincipal AuthUser user, @PathVariable Long applicationId) {
        return service.open(user, applicationId);
    }

    @GetMapping("/conversations/{id}")
    public MessagingService.Thread thread(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return service.thread(user, id);
    }

    @PostMapping("/conversations/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageDto send(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @Valid @RequestBody SendRequest req) {
        return service.send(user, id, req.body());
    }
}
