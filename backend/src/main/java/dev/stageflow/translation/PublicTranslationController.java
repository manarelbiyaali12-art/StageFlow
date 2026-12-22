package dev.stageflow.translation;

import dev.stageflow.company.CompanyService;
import dev.stageflow.internship.InternshipQueryService;
import java.util.LinkedHashMap;
import org.springframework.web.bind.annotation.*;

@RestController
public class PublicTranslationController {
    private final PublicTranslationService translator;
    private final InternshipQueryService offers;
    private final CompanyService companies;
    public PublicTranslationController(PublicTranslationService translator, InternshipQueryService offers, CompanyService companies) {
        this.translator = translator; this.offers = offers; this.companies = companies;
    }
    @GetMapping("/api/v1/internships/{id}/translation")
    public PublicTranslationService.Result offer(@PathVariable Long id, @RequestParam String lang, @RequestParam(defaultValue = "detail") String scope) {
        var o = offers.translationSource(id);
        var fields = new LinkedHashMap<String, String>();
        fields.put("title", o.title()); fields.put("summary", o.summary());
        if ("card".equals(scope)) return translator.translate(lang, fields);
        fields.put("description", o.description());
        fields.put("missions", o.missions()); fields.put("requirements", o.requirements()); fields.put("companyTagline", o.companyTagline());
        fields.put("companySector", o.companySector());
        return translator.translate(lang, fields);
    }
    @GetMapping("/api/v1/companies/{slug}/translation")
    public PublicTranslationService.Result company(@PathVariable String slug, @RequestParam String lang) {
        var c = companies.publicProfile(slug);
        var fields = new LinkedHashMap<String, String>();
        fields.put("tagline", c.tagline()); fields.put("sector", c.sector()); fields.put("description", c.description());
        fields.put("culture", c.culture()); fields.put("benefits", c.benefits());
        return translator.translate(lang, fields);
    }
}
