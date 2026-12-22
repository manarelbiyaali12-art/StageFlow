package dev.stageflow.admin;

import java.time.Instant;

import dev.stageflow.catalog.SkillFamily;
import jakarta.validation.constraints.*;

public final class AdminDtos {

    private AdminDtos() { }

    public record ReasonRequest(@Size(max = 500) String reason) { }

    public record ModerationRequest(@NotNull @Pattern(regexp = "PAUSE|ARCHIVE") String action, @NotBlank @Size(max = 500) String reason) { }

    public record ReportRequest(@NotNull Report.Reason reason, @Size(max = 1000) String details) { }

    public record ResolveReportRequest(@NotNull @Pattern(regexp = "RESOLVED|DISMISSED") String status, @Size(max = 500) String resolution) { }

    public record ReportDto(Long id, Long offerId, String offerTitle, String companyName, String reporterEmail,
                            Report.Reason reason, String details, String status, String resolution, Instant createdAt, Instant resolvedAt) {
        static ReportDto from(Report r) {
            return new ReportDto(r.getId(), r.getOffer().getId(), r.getOffer().getTitle(), r.getOffer().getCompany().getName(),
                    r.getReporter().getEmail(), r.getReason(), r.getDetails(), r.getStatus(), r.getResolution(), r.getCreatedAt(), r.getResolvedAt());
        }
    }

    public record AdminCompany(Long id, String name, String slug, String sector, String city, boolean verified,
                               Instant createdAt, long members, long offers) { }

    public record AdminOffer(Long id, String title, String companyName, String status, String moderationNote,
                             Instant publishedAt, long applications, long openReports) { }

    public record AuditDto(Long id, Long actorId, String actorEmail, String action, String targetType, Long targetId,
                           String details, Instant createdAt) { }

    public record SkillRequest(@NotBlank @Size(max = 60) String name, @NotNull SkillFamily family) { }

    public record CategoryRequest(@NotBlank @Size(max = 80) String name) { }
}
