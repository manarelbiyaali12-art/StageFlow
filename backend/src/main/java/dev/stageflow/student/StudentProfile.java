package dev.stageflow.student;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import dev.stageflow.catalog.Category;
import dev.stageflow.user.User;
import jakarta.persistence.*;

@Entity
@Table(name = "student_profiles")
public class StudentProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    private String headline;
    @Column(columnDefinition = "TEXT")
    private String bio;
    private String university;
    private String degree;

    @Enumerated(EnumType.STRING)
    @Column(name = "study_level")
    private StudyLevel studyLevel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "domain_category_id")
    private Category domain;

    private String city;
    @Column(name = "linkedin_url") private String linkedinUrl;
    @Column(name = "github_url") private String githubUrl;
    @Column(name = "portfolio_url") private String portfolioUrl;
    @Column(name = "available_from") private LocalDate availableFrom;
    @Column(name = "preferred_work_mode") private String preferredWorkMode;
    @Column(name = "preferred_type") private String preferredType;
    /** Comma-separated list, e.g. "Casablanca,Rabat" — small, never queried relationally. */
    @Column(name = "preferred_cities") private String preferredCities;
    @Column(name = "languages") private String languages;
    @Column(name = "public_profile", nullable = false) private boolean publicProfile = true;

    @OneToMany(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<StudentSkill> skills = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected StudentProfile() { }

    public StudentProfile(User user) {
        this.user = user;
    }

    @PrePersist void onCreate() { createdAt = updatedAt = Instant.now(); }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public List<String> preferredCityList() {
        if (preferredCities == null || preferredCities.isBlank()) return List.of();
        return List.of(preferredCities.split(",")).stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getHeadline() { return headline; }
    public void setHeadline(String headline) { this.headline = headline; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public String getUniversity() { return university; }
    public void setUniversity(String university) { this.university = university; }
    public String getDegree() { return degree; }
    public void setDegree(String degree) { this.degree = degree; }
    public StudyLevel getStudyLevel() { return studyLevel; }
    public void setStudyLevel(StudyLevel studyLevel) { this.studyLevel = studyLevel; }
    public Category getDomain() { return domain; }
    public void setDomain(Category domain) { this.domain = domain; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getLinkedinUrl() { return linkedinUrl; }
    public void setLinkedinUrl(String linkedinUrl) { this.linkedinUrl = linkedinUrl; }
    public String getGithubUrl() { return githubUrl; }
    public void setGithubUrl(String githubUrl) { this.githubUrl = githubUrl; }
    public String getPortfolioUrl() { return portfolioUrl; }
    public void setPortfolioUrl(String portfolioUrl) { this.portfolioUrl = portfolioUrl; }
    public LocalDate getAvailableFrom() { return availableFrom; }
    public void setAvailableFrom(LocalDate availableFrom) { this.availableFrom = availableFrom; }
    public String getPreferredWorkMode() { return preferredWorkMode; }
    public void setPreferredWorkMode(String preferredWorkMode) { this.preferredWorkMode = preferredWorkMode; }
    public String getPreferredType() { return preferredType; }
    public void setPreferredType(String preferredType) { this.preferredType = preferredType; }
    public String getPreferredCities() { return preferredCities; }
    public void setPreferredCities(String preferredCities) { this.preferredCities = preferredCities; }
    public String getLanguages() { return languages; }
    public void setLanguages(String languages) { this.languages = languages; }
    public boolean isPublicProfile() { return publicProfile; }
    public void setPublicProfile(boolean publicProfile) { this.publicProfile = publicProfile; }
    public List<StudentSkill> getSkills() { return skills; }
    public Instant getUpdatedAt() { return updatedAt; }
}
