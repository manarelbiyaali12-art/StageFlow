package dev.stageflow.mail;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationPreferenceRepository extends JpaRepository<NotificationPreference, Long> {

    List<NotificationPreference> findByEmailWeeklyDigestTrue();
}
