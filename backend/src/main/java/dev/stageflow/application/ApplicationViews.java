package dev.stageflow.application;

import java.util.List;

import dev.stageflow.application.ApplicationDtos.*;
import dev.stageflow.internship.OfferDtos.CompanyRef;
import dev.stageflow.student.StudentProfile;
import org.springframework.stereotype.Component;

/** Mapping Entity -> DTO for applications (kept out of controllers and entities). */
@Component
public class ApplicationViews {

    public StudentApplication studentRow(Application a) {
        return new StudentApplication(a.getId(), a.getOffer().getId(), a.getOffer().getTitle(), CompanyRef.from(a.getOffer().getCompany()),
                a.getOffer().getCity(), a.getStatus(), a.getMatchScore(), a.getSubmittedAt(), a.getUpdatedAt(),
                a.getStatus().canTransitionTo(ApplicationStatus.WITHDRAWN, ApplicationStatus.Actor.STUDENT));
    }

    public PipelineCard card(Application a) {
        StudentProfile p = a.getStudent();
        List<String> top = p.getSkills().stream().sorted((x, y) -> y.getLevel() - x.getLevel()).limit(4)
                .map(s -> s.getSkill().getName()).toList();
        return new PipelineCard(a.getId(), p.getId(), p.getUser().getFullName(), p.getHeadline(), p.getUniversity(),
                p.getStudyLevel() == null ? null : p.getStudyLevel().name(), a.getMatchScore(), a.getStatus(),
                a.getSubmittedAt(), a.getUpdatedAt(), top, a.getStatus().recruiterTargets());
    }
}
