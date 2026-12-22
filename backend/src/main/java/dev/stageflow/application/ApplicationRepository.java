package dev.stageflow.application;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    boolean existsByOfferIdAndStudentId(Long offerId, Long studentProfileId);

    Optional<Application> findByOfferIdAndStudentId(Long offerId, Long studentProfileId);

    @EntityGraph(attributePaths = {"offer", "offer.company"})
    List<Application> findByStudentIdOrderByUpdatedAtDesc(Long studentProfileId);

    @EntityGraph(attributePaths = {"offer", "offer.company", "student", "student.user"})
    Optional<Application> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"student", "student.user"})
    List<Application> findByOfferIdOrderBySubmittedAtDesc(Long offerId);

    @EntityGraph(attributePaths = {"offer", "student", "student.user"})
    @Query("select a from Application a where a.offer.company.id = :companyId order by a.submittedAt desc")
    List<Application> findByCompany(@Param("companyId") Long companyId);

    long countByOfferId(Long offerId);

    long countByOfferIdAndStatus(Long offerId, ApplicationStatus status);

    long countBySubmittedAtAfter(Instant since);

    @Query("select a.submittedAt from Application a where a.submittedAt >= :since")
    List<Instant> submittedSince(@Param("since") Instant since);

    @Query("select a.status, count(a) from Application a where a.student.id = :studentId group by a.status")
    List<Object[]> countByStatusForStudent(@Param("studentId") Long studentId);

    @Query("select a.status, count(a) from Application a where a.offer.company.id = :companyId group by a.status")
    List<Object[]> countByStatusForCompany(@Param("companyId") Long companyId);

    @Query("select a.offer.id from Application a where a.student.id = :studentId")
    List<Long> findOfferIdsByStudent(@Param("studentId") Long studentId);
}
