package dev.stageflow.mail;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationPreferenceService {

    public record PreferencesDto(boolean emailApplicationUpdates, boolean emailInterviews, boolean emailMessages, boolean emailWeeklyDigest) {
        static PreferencesDto from(NotificationPreference p) {
            return new PreferencesDto(p.isEmailApplicationUpdates(), p.isEmailInterviews(), p.isEmailMessages(), p.isEmailWeeklyDigest());
        }
    }

    private final NotificationPreferenceRepository repository;

    public NotificationPreferenceService(NotificationPreferenceRepository repository) {
        this.repository = repository;
    }

    /** No row yet = defaults (everything on except the weekly digest, which is opt-in). */
    @Transactional(readOnly = true)
    public boolean allows(Long userId, EmailCategory category) {
        return repository.findById(userId).map(p -> p.allows(category)).orElse(new NotificationPreference(userId).allows(category));
    }

    @Transactional(readOnly = true)
    public PreferencesDto get(Long userId) {
        return PreferencesDto.from(repository.findById(userId).orElse(new NotificationPreference(userId)));
    }

    @Transactional
    public PreferencesDto update(Long userId, PreferencesDto dto) {
        NotificationPreference p = repository.findById(userId).orElseGet(() -> repository.save(new NotificationPreference(userId)));
        p.update(dto.emailApplicationUpdates(), dto.emailInterviews(), dto.emailMessages(), dto.emailWeeklyDigest());
        return PreferencesDto.from(p);
    }
}
