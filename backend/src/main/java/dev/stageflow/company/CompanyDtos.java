package dev.stageflow.company;

import java.time.Instant;
import java.util.List;

import dev.stageflow.internship.OfferDtos.OfferCard;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class CompanyDtos {

    private CompanyDtos() { }

    public record CompanyCard(Long id, String name, String slug, String sector, String sizeRange, String city, String tagline,
                              String brandColor, boolean verified, long openOffers) { }

    public record CompanyProfile(Long id, String name, String slug, String sector, String sizeRange, String website, String city,
                                 String tagline, String description, String culture, String benefits, String linkedinUrl,
                                 String brandColor, boolean verified, Instant createdAt, List<OfferCard> openOffers,
                                 List<TeamMember> team) { }

    public record TeamMember(Long userId, String fullName, String jobTitle, CompanyMember.MemberRole role) { }

    private static final String URL = "^$|^https?://.{3,250}$";

    public record CompanyUpdateRequest(
            @Size(min = 2, max = 120) String name,
            @Size(max = 80) String sector,
            @Pattern(regexp = "^(1-10|11-50|51-200|201-1000|1000\\+)?$") String sizeRange,
            @Pattern(regexp = URL, message = "must be an http(s) URL") String website,
            @Size(max = 80) String city,
            @Size(max = 160) String tagline,
            @Size(max = 5000) String description,
            @Size(max = 3000) String culture,
            @Size(max = 3000) String benefits,
            @Pattern(regexp = URL, message = "must be an http(s) URL") String linkedinUrl,
            @Pattern(regexp = "^(#[0-9A-Fa-f]{6})?$") String brandColor) { }
}
