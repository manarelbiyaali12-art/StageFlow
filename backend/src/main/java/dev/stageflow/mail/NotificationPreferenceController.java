package dev.stageflow.mail;

import dev.stageflow.mail.NotificationPreferenceService.PreferencesDto;
import dev.stageflow.security.AuthUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Notifications")
@RestController
@RequestMapping("/api/v1/notification-preferences")
public class NotificationPreferenceController {

    private final NotificationPreferenceService service;

    public NotificationPreferenceController(NotificationPreferenceService service) {
        this.service = service;
    }

    @GetMapping
    public PreferencesDto get(@AuthenticationPrincipal AuthUser user) {
        return service.get(user.id());
    }

    @PutMapping
    public PreferencesDto update(@AuthenticationPrincipal AuthUser user, @RequestBody PreferencesDto dto) {
        return service.update(user.id(), dto);
    }
}
