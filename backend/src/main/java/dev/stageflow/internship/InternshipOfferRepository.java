package dev.stageflow.internship;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InternshipOfferRepository extends JpaRepository<InternshipOffer, Long>, JpaSpecificationExecutor<InternshipOffer> {

    /** Overrides the Specification finder to join-fetch the to-one associations (no N+1). */
    @Override
    @EntityGraph(attributePaths = {"company", "category"})
    Page<InternshipOffer> findAll(Specification<InternshipOffer> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"company", "category"})
    Optional<InternshipOffer> findWithCompanyById(Long id);

    @EntityGraph(attributePaths = {"company", "category"})
    Optional<InternshipOffer> findByIdAndCompanyId(Long id, Long companyId);

    @EntityGraph(attributePaths = {"company", "category"})
    List<InternshipOffer> findByCompanyIdOrderByUpdatedAtDesc(Long companyId);

    @EntityGraph(attributePaths = {"company", "category"})
    List<InternshipOffer> findByCompanyIdAndStatusOrderByPublishedAtDesc(Long companyId, OfferStatus status);

    /** Candidate pool for recommendations: open offers only. */
    @EntityGraph(attributePaths = {"company", "category"})
    @Query("select o from InternshipOffer o where o.status = 'PUBLISHED' and o.deadline >= :today order by o.publishedAt desc")
    List<InternshipOffer> findOpen(@Param("today") LocalDate today, Pageable pageable);

    @Query("select o.id from InternshipOffer o where o.status = 'PUBLISHED' and o.deadline >= :today order by o.id asc")
    List<Long> findOpenIds(@Param("today") LocalDate today, Pageable pageable);

    long countByStatus(OfferStatus status);

    long countByCompanyIdAndStatus(Long companyId, OfferStatus status);

    @Query("select o.company.id, count(o) from InternshipOffer o where o.company.id in :ids and o.status = 'PUBLISHED' and o.deadline >= :today group by o.company.id")
    List<Object[]> countOpenForCompanies(@Param("ids") Collection<Long> ids, @Param("today") LocalDate today);

    @Query("select count(o) from InternshipOffer o where o.status = 'PUBLISHED' and o.deadline >= :today")
    long countOpen(@Param("today") LocalDate today);

    @Modifying
    @Query("update InternshipOffer o set o.status = 'EXPIRED' where o.status in :statuses and o.deadline < :today")
    int expireOverdue(@Param("statuses") Collection<OfferStatus> statuses, @Param("today") LocalDate today);

    @Modifying
    @Query("update InternshipOffer o set o.viewCount = o.viewCount + 1 where o.id = :id")
    void incrementViews(@Param("id") Long id);

    @Query("""
            select o.city, count(o) from InternshipOffer o
            where o.status = 'PUBLISHED' and o.deadline >= :today group by o.city order by count(o) desc
            """)
    List<Object[]> countOpenByCity(@Param("today") LocalDate today);
}
