package dev.stageflow.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import dev.stageflow.admin.AuditService;
import dev.stageflow.application.ApplicationDtos.*;
import dev.stageflow.application.ApplicationStatus.Actor;
import dev.stageflow.company.RecruiterContext;
import dev.stageflow.interview.InterviewDtos.InterviewDto;
import dev.stageflow.interview.InterviewRepository;
import dev.stageflow.internship.InternshipOffer;
import dev.stageflow.internship.RecruiterOfferService;
import dev.stageflow.matching.MatchingEngine;
import dev.stageflow.messaging.ConversationRepository;
import dev.stageflow.notification.NotificationService;
import dev.stageflow.notification.NotificationType;
import dev.stageflow.shared.exception.BusinessRuleException;
import dev.stageflow.shared.exception.NotFoundException;
import dev.stageflow.student.StudentProfileRepository;
import dev.stageflow.student.StudentProfileService;
import dev.stageflow.user.User;
import dev.stageflow.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecruiterApplicationService {

    private final ApplicationRepository applications;
    private final ApplicationStatusHistoryRepository history;
    private final ApplicationNoteRepository notes;
    private final RecruiterOfferService offers;
    private final RecruiterContext recruiter;
    private final StudentProfileRepository profiles;
    private final StudentProfileService profileService;
    private final MatchingEngine matching;
    private final NotificationService notifications;
    private final InterviewRepository interviews;
    private final ConversationRepository conversations;
    private final UserRepository users;
    private final AuditService audit;
    private final ApplicationViews views;
    private final Clock clock;

    public RecruiterApplicationService(ApplicationRepository applications, ApplicationStatusHistoryRepository history,
                                       ApplicationNoteRepository notes, RecruiterOfferService offers, RecruiterContext recruiter,
                                       StudentProfileRepository profiles, StudentProfileService profileService,
                                       MatchingEngine matching, NotificationService notifications, InterviewRepository interviews,
                                       ConversationRepository conversations, UserRepository users, AuditService audit,
                                       ApplicationViews views, Clock clock) {
        this.applications = applications;
        this.history = history;
        this.notes = notes;
        this.offers = offers;
        this.recruiter = recruiter;
        this.profiles = profiles;
        this.profileService = profileService;
        this.matching = matching;
        this.notifications = notifications;
        this.interviews = interviews;
        this.conversations = conversations;
        this.users = users;
        this.audit = audit;
        this.views = views;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Pipeline pipeline(Long userId, Long offerId) {
        InternshipOffer offer = offers.owned(userId, offerId);
        List<PipelineCard> cards = applications.findByOfferIdOrderBySubmittedAtDesc(offerId).stream().map(views::card).toList();
        return new Pipeline(offer.getId(), offer.getTitle(), cards);
    }

    @Transactional(readOnly = true)
    public RecruiterApplicationDetail detail(Long userId, Long applicationId) {
        Application a = owned(userId, applicationId);
        var profile = profiles.findWithSkillsById(a.getStudent().getId()).orElseThrow();
        var live = matching.match(profile, a.getOffer(), LocalDate.now(clock));
        List<HistoryEntry> h = history.findByApplicationIdOrderByChangedAtAsc(a.getId()).stream().map(e -> HistoryEntry.from(e, true)).toList();
        List<NoteDto> n = notes.findByApplicationIdOrderByCreatedAtDesc(a.getId()).stream().map(NoteDto::from).toList();
        List<InterviewDto> iv = interviews.findByApplicationIdOrderByScheduledAtAsc(a.getId()).stream().map(i -> InterviewDto.of(i, true)).toList();
        Long conv = conversations.findByApplicationId(a.getId()).map(c -> c.getId()).orElse(null);
        return new RecruiterApplicationDetail(views.card(a), a.getOffer().getId(), a.getOffer().getTitle(),
                profileService.toCandidate(profile), a.getCoverLetter(), a.getResumeOriginalFilename(), live, h, n, iv, conv);
    }

    /**
     * Kanban move. The UI moves the card optimistically; if this throws, the UI rolls back.
     * Checks: ownership (404), legal transition for a recruiter (422).
     */
    @Transactional
    public PipelineCard changeStatus(Long userId, Long applicationId, ApplicationStatus target, String note) {
        Application a = owned(userId, applicationId);
        if (target == ApplicationStatus.INTERVIEW_SCHEDULED) {
            throw new BusinessRuleException("use-interview-scheduling", "Schedule an interview to move a candidate to this stage.");
        }
        ApplicationStatus from = a.transitionTo(target, Actor.RECRUITER);
        User actor = users.getReferenceById(userId);
        history.save(new ApplicationStatusHistory(a, from, target, actor, note == null || note.isBlank() ? null : note.trim()));
        notifications.notify(a.getStudent().getUser(), NotificationType.APPLICATION_STATUS_CHANGED,
                "Update on your application", statusMessage(target, a.getOffer().getTitle()),
                "/student/applications/" + a.getId());
        audit.log(userId, "APPLICATION_STATUS_CHANGED", "APPLICATION", a.getId(), from + " -> " + target);
        return views.card(a);
    }

    @Transactional
    public NoteDto addNote(Long userId, Long applicationId, String body) {
        Application a = owned(userId, applicationId);
        return NoteDto.from(notes.save(new ApplicationNote(a, users.getReferenceById(userId), body.trim())));
    }

    /** Recruiters only see applications to offers of their own company. Others -> 404. */
    @Transactional(readOnly = true)
    public Application owned(Long userId, Long applicationId) {
        Application a = applications.findDetailedById(applicationId).orElseThrow(() -> new NotFoundException("Application not found."));
        if (!a.getOffer().getCompany().getId().equals(recruiter.companyId(userId))) {
            throw new NotFoundException("Application not found.");
        }
        return a;
    }

    static String statusMessage(ApplicationStatus s, String offerTitle) {
        return switch (s) {
            case UNDER_REVIEW -> "Your application for " + offerTitle + " is being reviewed.";
            case SHORTLISTED -> "Good news! You've been shortlisted for " + offerTitle + ".";
            case ACCEPTED -> "Congratulations! Your application for " + offerTitle + " has been accepted.";
            case REJECTED -> "Your application for " + offerTitle + " was not retained this time.";
            default -> "Your application for " + offerTitle + " moved to " + s.name().replace('_', ' ').toLowerCase() + ".";
        };
    }
}
