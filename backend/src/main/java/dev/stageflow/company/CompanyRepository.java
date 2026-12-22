package dev.stageflow.company;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CompanyRepository extends JpaRepository<Company, Long> {

    Optional<Company> findBySlug(String slug);

    boolean existsBySlug(String slug);

    long countByVerifiedTrue();

    @Query("""
            select c from Company c
            where (:q is null or lower(c.name) like lower(concat('%', :q, '%')) or lower(c.sector) like lower(concat('%', :q, '%')))
              and (:verified is null or c.verified = :verified)
            """)
    Page<Company> search(@Param("q") String q, @Param("verified") Boolean verified, Pageable pageable);
}
