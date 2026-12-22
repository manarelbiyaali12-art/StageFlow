package dev.stageflow.favorite;

import java.time.Instant;

import dev.stageflow.internship.InternshipOffer;
import dev.stageflow.student.StudentProfile;
import jakarta.persistence.*;

@Entity
@Table(name = "favorites")
public class Favorite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_profile_id")
    private StudentProfile student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offer_id")
    private InternshipOffer offer;

    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected Favorite() { }

    public Favorite(StudentProfile student, InternshipOffer offer) {
        this.student = student;
        this.offer = offer;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public StudentProfile getStudent() { return student; }
    public InternshipOffer getOffer() { return offer; }
    public Instant getCreatedAt() { return createdAt; }
}
