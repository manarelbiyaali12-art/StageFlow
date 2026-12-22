package dev.stageflow.auth;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserTokenRepository extends JpaRepository<UserToken, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<UserToken> findByTokenHash(String tokenHash);

    long countByUserIdAndPurposeAndCreatedAtAfter(Long userId, TokenPurpose purpose, Instant after);

    Optional<UserToken> findFirstByUserIdAndPurposeOrderByCreatedAtDesc(Long userId, TokenPurpose purpose);

    /** Atomic single use: two concurrent clicks on the same link -> only one succeeds. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update UserToken t set t.usedAt = :now where t.id = :id and t.usedAt is null")
    int markUsed(@Param("id") Long id, @Param("now") Instant now);

    /** Issuing a new link invalidates the previous ones of the same purpose. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update UserToken t set t.usedAt = :now where t.user.id = :userId and t.purpose = :purpose and t.usedAt is null")
    int invalidateAll(@Param("userId") Long userId, @Param("purpose") TokenPurpose purpose, @Param("now") Instant now);

    @Modifying
    @Query("delete from UserToken t where t.expiresAt < :before")
    int purgeExpired(@Param("before") Instant before);
}
