package dev.stageflow.company;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyMemberRepository extends JpaRepository<CompanyMember, Long> {

    @EntityGraph(attributePaths = "company")
    Optional<CompanyMember> findByUserId(Long userId);

    @EntityGraph(attributePaths = "user")
    List<CompanyMember> findByCompanyId(Long companyId);

    @EntityGraph(attributePaths = "user")
    Optional<CompanyMember> findByIdAndCompanyId(Long id, Long companyId);

    long countByCompanyIdAndMemberRole(Long companyId, CompanyMember.MemberRole role);

    boolean existsByUserId(Long userId);
}
