package dev.stageflow.company;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyInvitationRepository extends JpaRepository<CompanyInvitation, Long> {

    @EntityGraph(attributePaths = {"company", "invitedBy"})
    Optional<CompanyInvitation> findByTokenHash(String tokenHash);

    @EntityGraph(attributePaths = "invitedBy")
    List<CompanyInvitation> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Optional<CompanyInvitation> findByIdAndCompanyId(Long id, Long companyId);

    List<CompanyInvitation> findByCompanyIdAndEmailIgnoreCaseAndAcceptedAtIsNullAndRevokedAtIsNull(Long companyId, String email);
}
