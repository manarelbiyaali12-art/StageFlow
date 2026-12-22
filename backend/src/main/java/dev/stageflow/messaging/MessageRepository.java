package dev.stageflow.messaging;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepository extends JpaRepository<Message, Long> {

    @EntityGraph(attributePaths = "sender")
    List<Message> findByConversationIdOrderBySentAtAsc(Long conversationId);

    @EntityGraph(attributePaths = "sender")
    Optional<Message> findFirstByConversationIdOrderBySentAtDesc(Long conversationId);
}
