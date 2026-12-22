package dev.stageflow.student;

import dev.stageflow.shared.exception.NotFoundException;
import org.springframework.stereotype.Component;

/** Small helper shared by modules that need "the current student's profile". */
@Component
public class StudentProfileLoader {

    private final StudentProfileRepository repository;

    public StudentProfileLoader(StudentProfileRepository repository) {
        this.repository = repository;
    }

    public StudentProfile withSkills(Long userId) {
        return repository.findWithSkillsByUserId(userId).orElseThrow(() -> new NotFoundException("Student profile not found."));
    }

    public StudentProfile basic(Long userId) {
        return repository.findByUserId(userId).orElseThrow(() -> new NotFoundException("Student profile not found."));
    }
}
