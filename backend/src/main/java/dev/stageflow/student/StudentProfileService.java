package dev.stageflow.student;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.stageflow.catalog.CatalogDtos.CategoryDto;
import dev.stageflow.catalog.CategoryRepository;
import dev.stageflow.catalog.Skill;
import dev.stageflow.catalog.SkillRepository;
import dev.stageflow.shared.exception.BadRequestException;
import dev.stageflow.student.StudentDtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentProfileService {

    private final StudentProfileLoader loader;
    private final ResumeRepository resumes;
    private final SkillRepository skills;
    private final CategoryRepository categories;

    public StudentProfileService(StudentProfileLoader loader, ResumeRepository resumes, SkillRepository skills,
                                 CategoryRepository categories) {
        this.loader = loader;
        this.resumes = resumes;
        this.skills = skills;
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public ProfileResponse get(Long userId) {
        return toResponse(loader.withSkills(userId));
    }

    @Transactional
    public ProfileResponse update(Long userId, ProfileUpdateRequest r) {
        StudentProfile p = loader.withSkills(userId);
        if (r.fullName() != null && !r.fullName().isBlank()) p.getUser().setFullName(r.fullName().trim());
        p.setHeadline(blankToNull(r.headline()));
        p.setBio(blankToNull(r.bio()));
        p.setUniversity(blankToNull(r.university()));
        p.setDegree(blankToNull(r.degree()));
        p.setStudyLevel(r.studyLevel());
        p.setDomain(r.domainCategoryId() == null ? null : categories.findById(r.domainCategoryId())
                .orElseThrow(() -> new BadRequestException("unknown-category", "Unknown category.")));
        p.setCity(blankToNull(r.city()));
        p.setLinkedinUrl(blankToNull(r.linkedinUrl()));
        p.setGithubUrl(blankToNull(r.githubUrl()));
        p.setPortfolioUrl(blankToNull(r.portfolioUrl()));
        p.setAvailableFrom(r.availableFrom());
        p.setPreferredWorkMode(blankToNull(r.preferredWorkMode()));
        p.setPreferredType(blankToNull(r.preferredType()));
        p.setPreferredCities(r.preferredCities() == null ? null : String.join(",", r.preferredCities().stream().map(String::trim).filter(s -> !s.isEmpty()).toList()));
        p.setLanguages(blankToNull(r.languages()));
        if (r.publicProfile() != null) p.setPublicProfile(r.publicProfile());
        return toResponse(p);
    }

    /** Replaces the whole skill set (simple, idempotent PUT semantics). */
    @Transactional
    public ProfileResponse updateSkills(Long userId, SkillsUpdateRequest r) {
        StudentProfile p = loader.withSkills(userId);
        Map<Long, Integer> wanted = new HashMap<>();
        r.skills().forEach(s -> wanted.put(s.skillId(), s.level()));
        List<Skill> found = skills.findAllById(wanted.keySet());
        if (found.size() != wanted.size()) throw new BadRequestException("unknown-skill", "One or more skills are unknown.");

        p.getSkills().removeIf(ss -> !wanted.containsKey(ss.getSkill().getId()));
        for (Skill s : found) {
            p.getSkills().stream().filter(ss -> ss.getSkill().getId().equals(s.getId())).findFirst()
                    .ifPresentOrElse(ss -> ss.setLevel(wanted.get(s.getId())),
                            () -> p.getSkills().add(new StudentSkill(p, s, wanted.get(s.getId()))));
        }
        return toResponse(p);
    }

    public CandidateProfile toCandidate(StudentProfile p) {
        return new CandidateProfile(p.getId(), p.getUser().getFullName(), p.getUser().getEmail(), p.getHeadline(), p.getBio(),
                p.getUniversity(), p.getDegree(), p.getStudyLevel(), p.getDomain() == null ? null : p.getDomain().getName(),
                p.getCity(), p.getLinkedinUrl(), p.getGithubUrl(), p.getPortfolioUrl(), p.getAvailableFrom(), p.getLanguages(),
                skillDtos(p));
    }

    private List<SkillLevelDto> skillDtos(StudentProfile p) {
        return p.getSkills().stream()
                .map(s -> new SkillLevelDto(s.getSkill().getId(), s.getSkill().getName(), s.getSkill().getFamily(), s.getLevel()))
                .sorted((a, b) -> b.level() - a.level()).toList();
    }

    private ProfileResponse toResponse(StudentProfile p) {
        List<ResumeDto> rs = resumes.findByProfileIdOrderByUploadedAtDesc(p.getId()).stream().map(ResumeDto::from).toList();
        List<CompletenessItem> checklist = new ArrayList<>();
        checklist.add(new CompletenessItem("headline", "Add a headline", p.getHeadline() != null));
        checklist.add(new CompletenessItem("education", "Add your school and degree", p.getUniversity() != null && p.getDegree() != null));
        checklist.add(new CompletenessItem("level", "Set your study level", p.getStudyLevel() != null));
        checklist.add(new CompletenessItem("domain", "Choose your field", p.getDomain() != null));
        checklist.add(new CompletenessItem("skills", "Add at least 5 skills", p.getSkills().size() >= 5));
        checklist.add(new CompletenessItem("preferences", "Set internship preferences", p.getPreferredType() != null && p.getPreferredWorkMode() != null));
        checklist.add(new CompletenessItem("availability", "Set your availability", p.getAvailableFrom() != null));
        checklist.add(new CompletenessItem("resume", "Upload a PDF resume", !rs.isEmpty()));
        checklist.add(new CompletenessItem("links", "Add LinkedIn or GitHub", p.getLinkedinUrl() != null || p.getGithubUrl() != null));
        checklist.add(new CompletenessItem("bio", "Write a short bio", p.getBio() != null));
        int done = (int) checklist.stream().filter(CompletenessItem::done).count();
        return new ProfileResponse(p.getId(), p.getUser().getId(), p.getUser().getFullName(), p.getUser().getEmail(),
                p.getHeadline(), p.getBio(), p.getUniversity(), p.getDegree(), p.getStudyLevel(), CategoryDto.from(p.getDomain()),
                p.getCity(), p.getLinkedinUrl(), p.getGithubUrl(), p.getPortfolioUrl(), p.getAvailableFrom(),
                p.getPreferredWorkMode(), p.getPreferredType(), p.preferredCityList(), p.getLanguages(), p.isPublicProfile(),
                skillDtos(p), rs, Math.round(100f * done / checklist.size()), checklist);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
