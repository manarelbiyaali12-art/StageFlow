package dev.stageflow.student;

import dev.stageflow.catalog.Skill;
import jakarta.persistence.*;

/** Association entity StudentProfile <-> Skill carrying a self-assessed level (1..5). */
@Entity
@Table(name = "student_skills")
public class StudentSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_profile_id")
    private StudentProfile profile;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_id")
    private Skill skill;

    @Column(nullable = false)
    private int level;

    protected StudentSkill() { }

    public StudentSkill(StudentProfile profile, Skill skill, int level) {
        this.profile = profile;
        this.skill = skill;
        this.level = level;
    }

    public Long getId() { return id; }
    public StudentProfile getProfile() { return profile; }
    public Skill getSkill() { return skill; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
}
