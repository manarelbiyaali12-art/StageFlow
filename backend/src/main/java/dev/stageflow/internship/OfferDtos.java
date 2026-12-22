package dev.stageflow.internship;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import dev.stageflow.catalog.CatalogDtos.CategoryDto;
import dev.stageflow.company.Company;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public final class OfferDtos {

    private OfferDtos() { }

    public record CompanyRef(Long id, String name, String slug, String brandColor, boolean verified, String city) {
        public static CompanyRef from(Company c) {
            return new CompanyRef(c.getId(), c.getName(), c.getSlug(), c.getBrandColor(), c.isVerified(), c.getCity());
        }
    }

    public record OfferSkillDto(Long skillId, String name, boolean required) {
        static OfferSkillDto from(OfferSkill s) { return new OfferSkillDto(s.getSkill().getId(), s.getSkill().getName(), s.isRequired()); }
    }

    public record OfferCard(Long id, String title, String summary, CompanyRef company, CategoryDto category, String city,
                            WorkMode workMode, InternshipType type, RequiredLevel level, int durationMonths, Integer stipendMad,
                            LocalDate deadline, Instant publishedAt, OfferStatus status, List<OfferSkillDto> skills) {
        public static OfferCard from(InternshipOffer o) {
            return new OfferCard(o.getId(), o.getTitle(), o.getSummary(), CompanyRef.from(o.getCompany()),
                    CategoryDto.from(o.getCategory()), o.getCity(), o.getWorkMode(), o.getType(), o.getLevel(),
                    o.getDurationMonths(), o.getStipendMad(), o.getDeadline(), o.getPublishedAt(), o.getStatus(),
                    o.getSkills().stream().map(OfferSkillDto::from).toList());
        }
    }

    public record OfferDetail(Long id, String title, String summary, String description, String missions, String requirements,
                              CompanyRef company, String companyTagline, String companySize, String companySector,
                              CategoryDto category, String city, WorkMode workMode, InternshipType type, RequiredLevel level,
                              int durationMonths, Integer stipendMad, int positions, LocalDate startDate, LocalDate deadline,
                              Instant publishedAt, OfferStatus status, int viewCount, boolean openForApplications,
                              List<OfferSkillDto> skills) {
        public static OfferDetail from(InternshipOffer o, LocalDate today) {
            Company c = o.getCompany();
            return new OfferDetail(o.getId(), o.getTitle(), o.getSummary(), o.getDescription(), o.getMissions(), o.getRequirements(),
                    CompanyRef.from(c), c.getTagline(), c.getSizeRange(), c.getSector(), CategoryDto.from(o.getCategory()),
                    o.getCity(), o.getWorkMode(), o.getType(), o.getLevel(), o.getDurationMonths(), o.getStipendMad(),
                    o.getPositions(), o.getStartDate(), o.getDeadline(), o.getPublishedAt(), o.getStatus(), o.getViewCount(),
                    o.isOpenForApplications(today), o.getSkills().stream().map(OfferSkillDto::from).toList());
        }
    }

    /** Recruiter view: detail + pipeline numbers + the transitions allowed right now. */
    public record RecruiterOffer(OfferDetail offer, long applicationsCount, long newApplicationsCount,
                                 Set<OfferStatus> allowedTransitions, String moderationNote, Instant updatedAt) { }

    public record SkillRequirement(@NotNull Long skillId, boolean required) { }

    public record OfferUpsertRequest(
            @NotBlank @Size(max = 140) String title,
            @NotBlank @Size(max = 280) String summary,
            @NotBlank @Size(max = 10000) String description,
            @Size(max = 5000) String missions,
            @Size(max = 5000) String requirements,
            @NotBlank @Size(max = 80) String city,
            @NotNull WorkMode workMode,
            @NotNull InternshipType type,
            @NotNull RequiredLevel level,
            @Min(1) @Max(12) int durationMonths,
            @PositiveOrZero Integer stipendMad,
            @Min(1) @Max(50) int positions,
            LocalDate startDate,
            @NotNull @FutureOrPresent LocalDate deadline,
            Long categoryId,
            @Size(max = 15) List<@Valid SkillRequirement> skills) { }

    public record TransitionRequest(@NotNull OfferStatus target) { }
}
