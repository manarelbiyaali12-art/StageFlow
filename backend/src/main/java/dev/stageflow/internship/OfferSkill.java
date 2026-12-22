package dev.stageflow.internship;

import dev.stageflow.catalog.Skill;
import jakarta.persistence.*;

@Entity
@Table(name = "offer_skills")
public class OfferSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offer_id")
    private InternshipOffer offer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_id")
    private Skill skill;

    /** true = must-have, false = nice-to-have (weighted 0.5 in Smart Match). */
    @Column(nullable = false)
    private boolean required;

    protected OfferSkill() { }

    public OfferSkill(InternshipOffer offer, Skill skill, boolean required) {
        this.offer = offer;
        this.skill = skill;
        this.required = required;
    }

    public Long getId() { return id; }
    public InternshipOffer getOffer() { return offer; }
    public Skill getSkill() { return skill; }
    public boolean isRequired() { return required; }
    public void setRequired(boolean required) { this.required = required; }
}
