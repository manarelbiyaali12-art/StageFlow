package dev.stageflow.security;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoginThrottleRepository extends JpaRepository<LoginThrottle, String> {

    /**
     * Single atomic statement (no read-modify-write race, safe with several backend instances):
     * creates the counter, increments it, or restarts it when the window is over.
     */
    @Modifying
    @Query(value = """
            INSERT INTO login_throttle (throttle_key, failures, window_started_at) VALUES (:key, 1, :now)
            ON DUPLICATE KEY UPDATE
              failures = IF(window_started_at < :windowStart, 1, failures + 1),
              window_started_at = IF(window_started_at < :windowStart, :now, window_started_at)
            """, nativeQuery = true)
    void recordFailure(@Param("key") String key, @Param("now") Instant now, @Param("windowStart") Instant windowStart);

    @Query("select coalesce(max(t.failures), 0) from LoginThrottle t where t.key = :key and t.windowStartedAt >= :windowStart")
    int failuresSince(@Param("key") String key, @Param("windowStart") Instant windowStart);

    @Modifying
    @Query("delete from LoginThrottle t where t.windowStartedAt < :before")
    int purgeOlderThan(@Param("before") Instant before);
}
