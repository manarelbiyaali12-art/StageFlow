package dev.stageflow.mail;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.repository.query.Param;

public interface OutboxEmailRepository extends JpaRepository<OutboxEmail, Long> {

    boolean existsByDedupKey(String dedupKey);

    @Query("select e.id from OutboxEmail e where e.status = 'PENDING' and e.nextAttemptAt <= :now "
            + "and (e.claimedUntil is null or e.claimedUntil < :now) order by e.id")
    List<Long> findDueIds(@Param("now") Instant now, Pageable pageable);

    /**
     * Atomic claim: exactly one dispatcher gets {@code 1}. If it crashes after sending but before marking the row SENT,
     * the lease simply expires and the e-mail is sent again: delivery is AT-LEAST-ONCE, never "exactly once".
     */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update OutboxEmail e set e.claimedUntil = :lease where e.id = :id and e.status = 'PENDING' "
            + "and e.nextAttemptAt <= :now and (e.claimedUntil is null or e.claimedUntil < :now)")
    int claim(@Param("id") Long id, @Param("now") Instant now, @Param("lease") Instant lease);

    List<OutboxEmail> findByRecipientEmailOrderByIdDesc(String recipientEmail);

    long countByStatus(OutboxEmail.Status status);
}
