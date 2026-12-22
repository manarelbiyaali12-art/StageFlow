package dev.stageflow.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SkillRepository extends JpaRepository<Skill, Long> {

    List<Skill> findAllByOrderByFamilyAscNameAsc();

    boolean existsByNameIgnoreCase(String name);
}
