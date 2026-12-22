package dev.stageflow.catalog;

public final class CatalogDtos {

    private CatalogDtos() { }

    public record SkillDto(Long id, String name, String slug, SkillFamily family) {
        public static SkillDto from(Skill s) { return new SkillDto(s.getId(), s.getName(), s.getSlug(), s.getFamily()); }
    }

    public record CategoryDto(Long id, String name, String slug) {
        public static CategoryDto from(Category c) { return c == null ? null : new CategoryDto(c.getId(), c.getName(), c.getSlug()); }
    }
}
