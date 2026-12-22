package dev.stageflow.student;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentProfileRepository extends JpaRepository<StudentProfile, Long> {

    /** Fetches skills in the same query: avoids the N+1 problem when computing a match. */
    @EntityGraph(attributePaths = {"skills", "skills.skill", "domain", "user"})
    Optional<StudentProfile> findWithSkillsByUserId(Long userId);

    @EntityGraph(attributePaths = {"skills", "skills.skill", "domain", "user"})
    Optional<StudentProfile> findWithSkillsById(Long id);

    Optional<StudentProfile> findByUserId(Long userId);
}
