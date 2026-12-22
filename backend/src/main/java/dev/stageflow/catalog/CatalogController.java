package dev.stageflow.catalog;

import java.util.List;

import dev.stageflow.catalog.CatalogDtos.CategoryDto;
import dev.stageflow.catalog.CatalogDtos.SkillDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/catalog")
public class CatalogController {

    private final SkillRepository skills;
    private final CategoryRepository categories;

    public CatalogController(SkillRepository skills, CategoryRepository categories) {
        this.skills = skills;
        this.categories = categories;
    }

    @GetMapping("/skills")
    public List<SkillDto> skills() {
        return skills.findAllByOrderByFamilyAscNameAsc().stream().map(SkillDto::from).toList();
    }

    @GetMapping("/categories")
    public List<CategoryDto> categories() {
        return categories.findAllByOrderByNameAsc().stream().map(CategoryDto::from).toList();
    }
}
