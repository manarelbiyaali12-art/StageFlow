package dev.stageflow.security;

import dev.stageflow.user.Role;

/**
 * The authenticated principal available in controllers via {@code @AuthenticationPrincipal}.
 * {@code sessionId} is null only for access tokens issued before 1.2.0 (they expire within minutes).
 */
public record AuthUser(Long id, String email, String fullName, Role role, String sessionId) {

    public boolean is(Role r) { return role == r; }
}
