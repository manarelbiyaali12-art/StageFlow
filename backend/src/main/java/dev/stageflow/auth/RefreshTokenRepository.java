package dev.stageflow.auth;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * SELECT ... FOR UPDATE: concurrent refreshes of the same token are serialized, and the second one reads the
     * CURRENT row (not its REPEATABLE READ snapshot). Without the lock, the loser saw revoked_at = NULL in its
     * snapshot and wrongly concluded "token reuse" (bug found by RefreshTokenConcurrencyIntegrationTest).
     */
    /** Unlocked peek used only to learn which session to lock first (lock order: session, then token). */
    @Query("select t.familyId from RefreshToken t where t.tokenHash = :hash")
    Optional<String> findFamilyIdByTokenHash(@Param("hash") String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from RefreshToken t join fetch t.user where t.tokenHash = :hash")
    Optional<RefreshToken> findByTokenHashForUpdate(@Param("hash") String tokenHash);

    /**
     * Atomic "claim": only ONE concurrent request can flip revoked_at from NULL.
     * MySQL row locking makes the second UPDATE see the committed value and match 0 rows.
     * This replaces the read-then-write race of v1.0 (two parallel refreshes could both succeed).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update RefreshToken t set t.revokedAt = :now, t.revokeReason = dev.stageflow.auth.RevokeReason.ROTATED
            where t.id = :id and t.revokedAt is null
            """)
    int claimForRotation(@Param("id") Long id, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update RefreshToken t set t.revokedAt = :now, t.revokeReason = :reason where t.familyId = :family and t.revokedAt is null")
    int revokeFamily(@Param("family") String familyId, @Param("now") Instant now, @Param("reason") RevokeReason reason);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update RefreshToken t set t.revokedAt = :now, t.revokeReason = :reason where t.user.id = :userId and t.revokedAt is null")
    int revokeAllForUser(@Param("userId") Long userId, @Param("now") Instant now, @Param("reason") RevokeReason reason);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update RefreshToken t set t.revokedAt = :now, t.revokeReason = :reason where t.user.id = :userId and t.familyId <> :keep and t.revokedAt is null")
    int revokeAllExceptFamily(@Param("userId") Long userId, @Param("keep") String keepFamilyId, @Param("now") Instant now,
                              @Param("reason") RevokeReason reason);

    /** Housekeeping: expired tokens are useless; revoked ones are kept 30 days for forensics. */
    @Modifying
    @Query("delete from RefreshToken t where t.expiresAt < :expiredBefore or (t.revokedAt is not null and t.revokedAt < :revokedBefore)")
    int purge(@Param("expiredBefore") Instant expiredBefore, @Param("revokedBefore") Instant revokedBefore);
}
