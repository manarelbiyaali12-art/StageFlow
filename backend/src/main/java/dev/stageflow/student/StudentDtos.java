package dev.stageflow.student;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import dev.stageflow.catalog.CatalogDtos.CategoryDto;
import dev.stageflow.catalog.SkillFamily;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public final class StudentDtos {

    private StudentDtos() { }

    public record SkillLevelDto(Long skillId, String name, SkillFamily family, int level) { }

    /** textStatus: EXTRACTED / EMPTY / FAILED, or null while not processed yet (Smart Match 2.0 reads the CV text). */
    public record ResumeDto(Long id, String label, String originalFilename, long sizeBytes, Instant uploadedAt, String textStatus) {
        public static ResumeDto from(Resume r) {
            return new ResumeDto(r.getId(), r.getLabel(), r.getOriginalFilename(), r.getSizeBytes(), r.getUploadedAt(),
                    r.getTextStatus() == null ? null : r.getTextStatus().name());
        }
    }

    public record CompletenessItem(String key, String label, boolean done) { }

    public record ProfileResponse(Long id, Long userId, String fullName, String email, String headline, String bio,
                                  String university, String degree, StudyLevel studyLevel, CategoryDto domain, String city,
                                  String linkedinUrl, String githubUrl, String portfolioUrl, LocalDate availableFrom,
                                  String preferredWorkMode, String preferredType, List<String> preferredCities,
                                  String languages, boolean publicProfile, List<SkillLevelDto> skills,
                                  List<ResumeDto> resumes, int completeness, List<CompletenessItem> checklist) { }

    private static final String URL = "^$|^https?://.{3,250}$";

    public record ProfileUpdateRequest(
            @Size(max = 120) String fullName,
            @Size(max = 160) String headline,
            @Size(max = 3000) String bio,
            @Size(max = 160) String university,
            @Size(max = 160) String degree,
            StudyLevel studyLevel,
            Long domainCategoryId,
            @Size(max = 80) String city,
            @Pattern(regexp = URL, message = "must be an http(s) URL") String linkedinUrl,
            @Pattern(regexp = URL, message = "must be an http(s) URL") String githubUrl,
            @Pattern(regexp = URL, message = "must be an http(s) URL") String portfolioUrl,
            LocalDate availableFrom,
            @Pattern(regexp = "^(ONSITE|HYBRID|REMOTE|ANY)?$") String preferredWorkMode,
            @Pattern(regexp = "^(PFE|PFA|INITIATION|SUMMER|ANY)?$") String preferredType,
            @Size(max = 5) List<@Size(max = 60) String> preferredCities,
            @Size(max = 255) String languages,
            Boolean publicProfile) { }

    public record SkillLevelRequest(@NotNull Long skillId, @Min(1) @Max(5) int level) { }

    public record SkillsUpdateRequest(@NotNull @Size(max = 40) List<@Valid SkillLevelRequest> skills) { }

    /** What a recruiter may see about an applicant (no private contact data beyond the application context). */
    public record CandidateProfile(Long profileId, String fullName, String email, String headline, String bio, String university,
                                   String degree, StudyLevel studyLevel, String domain, String city, String linkedinUrl,
                                   String githubUrl, String portfolioUrl, LocalDate availableFrom, String languages,
                                   List<SkillLevelDto> skills) { }
}
