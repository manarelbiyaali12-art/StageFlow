package dev.stageflow.application;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationNoteRepository extends JpaRepository<ApplicationNote, Long> {

    @EntityGraph(attributePaths = "author")
    List<ApplicationNote> findByApplicationIdOrderByCreatedAtDesc(Long applicationId);
}
