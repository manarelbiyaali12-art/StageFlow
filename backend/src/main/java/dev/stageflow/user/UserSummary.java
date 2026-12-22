package dev.stageflow.user;

import java.time.Instant;

public record UserSummary(Long id, String email, String fullName, Role role, UserStatus status, Instant createdAt, Instant lastLoginAt) {

    public static UserSummary from(User u) {
        return new UserSummary(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.getStatus(), u.getCreatedAt(), u.getLastLoginAt());
    }
}
