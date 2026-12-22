package dev.stageflow.admin;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRepository extends JpaRepository<Report, Long> {

    long countByStatus(String status);

    @EntityGraph(attributePaths = {"reporter", "offer", "offer.company"})
    List<Report> findAllByOrderByCreatedAtDesc();

    boolean existsByReporterIdAndOfferIdAndStatus(Long reporterId, Long offerId, String status);
}
