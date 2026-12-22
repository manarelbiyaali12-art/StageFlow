package dev.stageflow.auth;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserSessionRepository extends JpaRepository<UserSession, String> {

    /** Hot path (every authenticated request): primary-key lookup + owner check, no entity loaded. */
    boolean existsByIdAndUserIdAndRevokedAtIsNull(String id, Long userId);

    /** A session whose last refresh is older than the refresh-token lifetime is dead even if nobody revoked it. */
    List<UserSession> findByUserIdAndRevokedAtIsNullAndLastActiveAtAfterOrderByLastActiveAtDesc(Long userId, Instant liveAfter);

    /**
     * LOCK ORDER RULE (deadlock prevention): every transaction that touches both tables locks/updates
     * {@code user_sessions} FIRST and {@code refresh_tokens} SECOND. Refresh rotation uses this method before it
     * locks the token row; revocation updates sessions before tokens. See ADR-030.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from UserSession s where s.id = :id")
    Optional<UserSession> findByIdForUpdate(@Param("id") String id);

    /** Ownership is part of the query: a session id of someone else is simply "not found" (no IDOR). */
    Optional<UserSession> findByIdAndUserId(String id, Long userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update UserSession s set s.revokedAt = :now, s.revokeReason = :reason where s.id = :id and s.revokedAt is null")
    int revokeOne(@Param("id") String id, @Param("now") Instant now, @Param("reason") RevokeReason reason);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update UserSession s set s.revokedAt = :now, s.revokeReason = :reason where s.userId = :userId and s.revokedAt is null")
    int revokeAllForUser(@Param("userId") Long userId, @Param("now") Instant now, @Param("reason") RevokeReason reason);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update UserSession s set s.revokedAt = :now, s.revokeReason = :reason where s.userId = :userId and s.id <> :keep and s.revokedAt is null")
    int revokeAllExcept(@Param("userId") Long userId, @Param("keep") String keep, @Param("now") Instant now,
                        @Param("reason") RevokeReason reason);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update UserSession s set s.lastActiveAt = :now where s.id = :id and s.revokedAt is null")
    int touch(@Param("id") String id, @Param("now") Instant now);

    @Modifying
    @Query("delete from UserSession s where s.revokedAt < :revokedBefore or s.lastActiveAt < :inactiveBefore")
    int purge(@Param("revokedBefore") Instant revokedBefore, @Param("inactiveBefore") Instant inactiveBefore);
}
