package dev.stageflow.application;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApplicationStatusHistoryRepository extends JpaRepository<ApplicationStatusHistory, Long> {

    @EntityGraph(attributePaths = "changedBy")
    List<ApplicationStatusHistory> findByApplicationIdOrderByChangedAtAsc(Long applicationId);

    @EntityGraph(attributePaths = {"application", "application.offer", "application.offer.company"})
    @Query("select h from ApplicationStatusHistory h where h.application.student.id = :studentId order by h.changedAt desc")
    List<ApplicationStatusHistory> recentForStudent(@Param("studentId") Long studentId, Pageable pageable);

    @EntityGraph(attributePaths = {"application", "application.offer", "application.student", "application.student.user"})
    @Query("select h from ApplicationStatusHistory h where h.application.offer.company.id = :companyId order by h.changedAt desc")
    List<ApplicationStatusHistory> recentForCompany(@Param("companyId") Long companyId, Pageable pageable);

    @Query("select h from ApplicationStatusHistory h where h.application.offer.company.id = :companyId")
    List<ApplicationStatusHistory> allForCompany(@Param("companyId") Long companyId);
}
