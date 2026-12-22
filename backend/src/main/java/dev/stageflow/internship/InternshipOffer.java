package dev.stageflow.internship;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import dev.stageflow.catalog.Category;
import dev.stageflow.company.Company;
import dev.stageflow.shared.exception.BusinessRuleException;
import dev.stageflow.user.User;
import jakarta.persistence.*;

@Entity
@Table(name = "internship_offers")
public class InternshipOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id")
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(nullable = false, length = 140) private String title;
    @Column(nullable = false, length = 280) private String summary;
    @Column(nullable = false, columnDefinition = "TEXT") private String description;
    @Column(columnDefinition = "TEXT") private String missions;
    @Column(columnDefinition = "TEXT") private String requirements;
    @Column(nullable = false, length = 80) private String city;

    @Enumerated(EnumType.STRING) @Column(name = "work_mode", nullable = false) private WorkMode workMode;
    @Enumerated(EnumType.STRING) @Column(name = "internship_type", nullable = false) private InternshipType type;
    @Enumerated(EnumType.STRING) @Column(name = "study_level", nullable = false) private RequiredLevel level;

    @Column(name = "duration_months", nullable = false) private int durationMonths;
    @Column(name = "stipend_mad") private Integer stipendMad;
    @Column(nullable = false) private int positions = 1;
    @Column(name = "start_date") private LocalDate startDate;
    @Column(nullable = false) private LocalDate deadline;

    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private OfferStatus status = OfferStatus.DRAFT;
    @Column(name = "view_count", nullable = false) private int viewCount;
    @Column(name = "moderation_note", length = 500) private String moderationNote;
    @Column(name = "published_at") private Instant publishedAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @OneToMany(mappedBy = "offer", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("required DESC, id ASC")
    private List<OfferSkill> skills = new ArrayList<>();

    protected InternshipOffer() { }

    public InternshipOffer(Company company, User createdBy) {
        this.company = company;
        this.createdBy = createdBy;
    }

    @PrePersist void onCreate() { createdAt = updatedAt = Instant.now(); }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    /** Business rule BR-OFF-03: only PUBLISHED offers whose deadline is not past accept applications. */
    /** Drafts and archived offers are private to their company (never exposed through any public or student endpoint). */
    public boolean isPubliclyVisible() {
        return status != OfferStatus.DRAFT && status != OfferStatus.ARCHIVED;
    }

    public boolean isOpenForApplications(LocalDate today) {
        return status == OfferStatus.PUBLISHED && !deadline.isBefore(today);
    }

    public void transitionTo(OfferStatus target, LocalDate today) {
        if (!status.canTransitionTo(target)) {
            throw new BusinessRuleException("invalid-offer-transition",
                    "An offer cannot go from %s to %s.".formatted(status, target));
        }
        if (target == OfferStatus.PUBLISHED) {
            if (deadline.isBefore(today)) {
                throw new BusinessRuleException("deadline-past", "Set a future deadline before publishing.");
            }
            if (publishedAt == null) publishedAt = Instant.now();
        }
        this.status = target;
    }

    /** System transition used by the expiry job (bypasses user rules on purpose). */
    public void expire() { this.status = OfferStatus.EXPIRED; }

    public void moderate(OfferStatus target, String note) {
        this.status = target;
        this.moderationNote = note;
    }

    public void replaceSkills(List<OfferSkill> newSkills) {
        skills.clear();
        skills.addAll(newSkills);
    }

    public void incrementViews() { viewCount++; }

    /** Demo seeding only: realistic publication dates and view counts. */
    public void seedStats(Instant published, int views) { this.publishedAt = published; this.viewCount = views; }

    public Long getId() { return id; }
    public Company getCompany() { return company; }
    public User getCreatedBy() { return createdBy; }
    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getMissions() { return missions; }
    public void setMissions(String missions) { this.missions = missions; }
    public String getRequirements() { return requirements; }
    public void setRequirements(String requirements) { this.requirements = requirements; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public WorkMode getWorkMode() { return workMode; }
    public void setWorkMode(WorkMode workMode) { this.workMode = workMode; }
    public InternshipType getType() { return type; }
    public void setType(InternshipType type) { this.type = type; }
    public RequiredLevel getLevel() { return level; }
    public void setLevel(RequiredLevel level) { this.level = level; }
    public int getDurationMonths() { return durationMonths; }
    public void setDurationMonths(int durationMonths) { this.durationMonths = durationMonths; }
    public Integer getStipendMad() { return stipendMad; }
    public void setStipendMad(Integer stipendMad) { this.stipendMad = stipendMad; }
    public int getPositions() { return positions; }
    public void setPositions(int positions) { this.positions = positions; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getDeadline() { return deadline; }
    public void setDeadline(LocalDate deadline) { this.deadline = deadline; }
    public OfferStatus getStatus() { return status; }
    public int getViewCount() { return viewCount; }
    public String getModerationNote() { return moderationNote; }
    public Instant getPublishedAt() { return publishedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<OfferSkill> getSkills() { return skills; }
}
