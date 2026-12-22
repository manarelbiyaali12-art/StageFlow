package dev.stageflow.catalog;

import jakarta.persistence.*;

@Entity
@Table(name = "skills")
public class Skill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 60)
    private String name;

    @Column(nullable = false, unique = true, length = 60)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SkillFamily family;

    protected Skill() { }

    public Skill(String name, String slug, SkillFamily family) {
        this.name = name;
        this.slug = slug;
        this.family = family;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getSlug() { return slug; }
    public SkillFamily getFamily() { return family; }
}
