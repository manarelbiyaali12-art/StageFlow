package dev.stageflow.messaging;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findByApplicationId(Long applicationId);

    @EntityGraph(attributePaths = {"application", "application.offer", "application.offer.company", "application.student", "application.student.user"})
    Optional<Conversation> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"application", "application.offer", "application.offer.company", "application.student", "application.student.user"})
    @Query("select c from Conversation c where c.application.student.user.id = :userId order by c.lastMessageAt desc")
    List<Conversation> findForStudent(@Param("userId") Long userId);

    @EntityGraph(attributePaths = {"application", "application.offer", "application.offer.company", "application.student", "application.student.user"})
    @Query("select c from Conversation c where c.application.offer.company.id = :companyId order by c.lastMessageAt desc")
    List<Conversation> findForCompany(@Param("companyId") Long companyId);
}
