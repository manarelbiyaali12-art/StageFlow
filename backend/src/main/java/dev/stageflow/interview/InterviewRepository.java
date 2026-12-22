package dev.stageflow.interview;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InterviewRepository extends JpaRepository<Interview, Long> {

    String GRAPH_A = "application";

    @EntityGraph(attributePaths = {"application", "application.offer", "application.offer.company", "application.student", "application.student.user"})
    Optional<Interview> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"application", "application.offer", "application.offer.company", "application.student", "application.student.user"})
    @Query("select i from Interview i where i.application.offer.company.id = :companyId order by i.scheduledAt asc")
    List<Interview> findForCompany(@Param("companyId") Long companyId);

    @EntityGraph(attributePaths = {"application", "application.offer", "application.offer.company"})
    @Query("select i from Interview i where i.application.student.id = :studentId order by i.scheduledAt asc")
    List<Interview> findForStudent(@Param("studentId") Long studentId);

    List<Interview> findByApplicationIdOrderByScheduledAtAsc(Long applicationId);

    @EntityGraph(attributePaths = {"application", "application.offer", "application.offer.company", "application.student", "application.student.user"})
    @Query("""
            select i from Interview i where i.reminderSentAt is null and i.status in ('PROPOSED','CONFIRMED')
            and i.scheduledAt > :from and i.scheduledAt <= :to
            """)
    List<Interview> dueForReminder(@Param("from") Instant from, @Param("to") Instant to);

    @Query("select count(i) from Interview i where i.application.student.id = :studentId and i.scheduledAt > :now and i.status in ('PROPOSED','CONFIRMED','RESCHEDULE_REQUESTED')")
    long countUpcomingForStudent(@Param("studentId") Long studentId, @Param("now") Instant now);

    @Query("select count(i) from Interview i where i.application.offer.company.id = :companyId and i.scheduledAt > :now and i.status in ('PROPOSED','CONFIRMED','RESCHEDULE_REQUESTED')")
    long countUpcomingForCompany(@Param("companyId") Long companyId, @Param("now") Instant now);
}
