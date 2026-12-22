package dev.stageflow.application;

import java.time.Instant;

import dev.stageflow.application.ApplicationStatus.Actor;
import dev.stageflow.internship.InternshipOffer;
import dev.stageflow.shared.exception.BusinessRuleException;
import dev.stageflow.student.StudentProfile;
import jakarta.persistence.*;

@Entity
@Table(name = "applications")
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offer_id")
    private InternshipOffer offer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_profile_id")
    private StudentProfile student;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ApplicationStatus status = ApplicationStatus.SUBMITTED;

    @Column(name = "cover_letter", columnDefinition = "TEXT") private String coverLetter;
    @Column(name = "resume_original_filename") private String resumeOriginalFilename;
    @Column(name = "resume_storage_key", length = 36) private String resumeStorageKey;
    @Column(name = "match_score") private Integer matchScore;
    @Column(name = "submitted_at", nullable = false) private Instant submittedAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Column(name = "decided_at") private Instant decidedAt;

    protected Application() { }

    public Application(InternshipOffer offer, StudentProfile student, String coverLetter,
                       String resumeOriginalFilename, String resumeStorageKey, Integer matchScore) {
        this.offer = offer;
        this.student = student;
        this.coverLetter = coverLetter;
        this.resumeOriginalFilename = resumeOriginalFilename;
        this.resumeStorageKey = resumeStorageKey;
        this.matchScore = matchScore;
        this.submittedAt = this.updatedAt = Instant.now();
    }

    /** Encapsulated transition: the entity refuses illegal moves, whatever the caller. */
    public ApplicationStatus transitionTo(ApplicationStatus target, Actor actor) {
        if (!status.canTransitionTo(target, actor)) {
            throw new BusinessRuleException("invalid-application-transition",
                    "Cannot move an application from %s to %s.".formatted(status, target));
        }
        ApplicationStatus previous = status;
        status = target;
        updatedAt = Instant.now();
        if (target == ApplicationStatus.ACCEPTED || target == ApplicationStatus.REJECTED) {
            decidedAt = updatedAt;
        }
        return previous;
    }

    public Long getId() { return id; }
    public InternshipOffer getOffer() { return offer; }
    public StudentProfile getStudent() { return student; }
    public ApplicationStatus getStatus() { return status; }
    public String getCoverLetter() { return coverLetter; }
    public String getResumeOriginalFilename() { return resumeOriginalFilename; }
    public String getResumeStorageKey() { return resumeStorageKey; }
    public Integer getMatchScore() { return matchScore; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getDecidedAt() { return decidedAt; }

    /** Test/demo helper to backdate timelines realistically. */
    public void backdate(Instant submitted) { this.submittedAt = submitted; this.updatedAt = submitted; }
    public void touch(Instant at) { this.updatedAt = at; if (status == ApplicationStatus.ACCEPTED || status == ApplicationStatus.REJECTED) decidedAt = at; }
}
