package dev.stageflow.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import dev.stageflow.application.ApplicationDtos.*;
import dev.stageflow.application.ApplicationStatus.Actor;
import dev.stageflow.company.CompanyMember;
import dev.stageflow.company.CompanyMemberRepository;
import dev.stageflow.interview.InterviewDtos.InterviewDto;
import dev.stageflow.interview.InterviewRepository;
import dev.stageflow.internship.InternshipOffer;
import dev.stageflow.internship.InternshipOfferRepository;
import dev.stageflow.matching.MatchingEngine;
import dev.stageflow.messaging.ConversationRepository;
import dev.stageflow.notification.NotificationService;
import dev.stageflow.notification.NotificationType;
import dev.stageflow.shared.exception.BusinessRuleException;
import dev.stageflow.shared.exception.ConflictException;
import dev.stageflow.shared.exception.NotFoundException;
import dev.stageflow.student.FileStorageService;
import dev.stageflow.student.Resume;
import dev.stageflow.student.ResumeService;
import dev.stageflow.student.StudentProfile;
import dev.stageflow.student.StudentProfileLoader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentApplicationService {

    private final ApplicationRepository applications;
    private final ApplicationStatusHistoryRepository history;
    private final InternshipOfferRepository offers;
    private final StudentProfileLoader profiles;
    private final ResumeService resumes;
    private final FileStorageService storage;
    private final MatchingEngine matching;
    private final NotificationService notifications;
    private final CompanyMemberRepository members;
    private final InterviewRepository interviews;
    private final ConversationRepository conversations;
    private final ApplicationViews views;
    private final Clock clock;

    public StudentApplicationService(ApplicationRepository applications, ApplicationStatusHistoryRepository history,
                                     InternshipOfferRepository offers, StudentProfileLoader profiles, ResumeService resumes,
                                     FileStorageService storage, MatchingEngine matching, NotificationService notifications,
                                     CompanyMemberRepository members, InterviewRepository interviews,
                                     ConversationRepository conversations, ApplicationViews views, Clock clock) {
        this.applications = applications;
        this.history = history;
        this.offers = offers;
        this.profiles = profiles;
        this.resumes = resumes;
        this.storage = storage;
        this.matching = matching;
        this.notifications = notifications;
        this.members = members;
        this.interviews = interviews;
        this.conversations = conversations;
        this.views = views;
        this.clock = clock;
    }

    /**
     * Submits an application. One transaction: application + first history entry + notifications.
     * Business rules: offer open (BR-OFF-03), no duplicate (BR-APP-01, also enforced by a UNIQUE key),
     * resume must belong to the student, resume is snapshotted (BR-APP-04).
     */
    @Transactional
    public StudentApplicationDetail apply(Long userId, Long offerId, ApplyRequest req) {
        StudentProfile student = profiles.withSkills(userId);
        InternshipOffer offer = offers.findWithCompanyById(offerId).orElseThrow(() -> new NotFoundException("Offer not found."));
        LocalDate today = LocalDate.now(clock);
        if (!offer.isOpenForApplications(today)) {
            throw new BusinessRuleException("offer-closed", "This offer is no longer accepting applications.");
        }
        if (applications.existsByOfferIdAndStudentId(offerId, student.getId())) {
            throw new ConflictException("duplicate-application", "You have already applied to this internship.");
        }
        String filename = null;
        String key = null;
        if (req.resumeId() != null) {
            Resume r = resumes.owned(userId, req.resumeId());
            key = storage.copy(r.getStorageKey());
            filename = r.getOriginalFilename();
        }
        int score = matching.match(student, offer, today).score();
        Application a = applications.save(new Application(offer, student, blank(req.coverLetter()), filename, key, score));
        history.save(new ApplicationStatusHistory(a, null, ApplicationStatus.SUBMITTED, student.getUser(), null));

        List<CompanyMember> team = members.findByCompanyId(offer.getCompany().getId());
        notifications.notifyAll(team.stream().map(CompanyMember::getUser).toList(), NotificationType.APPLICATION_RECEIVED,
                "New application for " + offer.getTitle(), student.getUser().getFullName() + " applied.",
                "/recruiter/offers/" + offer.getId() + "/pipeline?application=" + a.getId());
        return detailOf(a);
    }

    @Transactional(readOnly = true)
    public List<StudentApplication> list(Long userId) {
        StudentProfile p = profiles.basic(userId);
        return applications.findByStudentIdOrderByUpdatedAtDesc(p.getId()).stream().map(views::studentRow).toList();
    }

    @Transactional(readOnly = true)
    public StudentApplicationDetail detail(Long userId, Long applicationId) {
        return detailOf(owned(userId, applicationId));
    }

    @Transactional
    public StudentApplicationDetail withdraw(Long userId, Long applicationId, String reason) {
        Application a = owned(userId, applicationId);
        ApplicationStatus from = a.transitionTo(ApplicationStatus.WITHDRAWN, Actor.STUDENT);
        history.save(new ApplicationStatusHistory(a, from, ApplicationStatus.WITHDRAWN, a.getStudent().getUser(), blank(reason)));
        notifications.notifyAll(members.findByCompanyId(a.getOffer().getCompany().getId()).stream().map(CompanyMember::getUser).toList(),
                NotificationType.APPLICATION_WITHDRAWN, "Application withdrawn",
                a.getStudent().getUser().getFullName() + " withdrew from " + a.getOffer().getTitle() + ".",
                "/recruiter/offers/" + a.getOffer().getId() + "/pipeline");
        return detailOf(a);
    }

    @Transactional(readOnly = true)
    public Application owned(Long userId, Long applicationId) {
        Application a = applications.findDetailedById(applicationId).orElseThrow(() -> new NotFoundException("Application not found."));
        if (!a.getStudent().getUser().getId().equals(userId)) {
            throw new NotFoundException("Application not found.");
        }
        return a;
    }

    private StudentApplicationDetail detailOf(Application a) {
        // internal recruiter notes on transitions are hidden from the student, except the student's own withdraw reason
        List<HistoryEntry> h = history.findByApplicationIdOrderByChangedAtAsc(a.getId()).stream()
                .map(e -> HistoryEntry.from(e, e.getToStatus() == ApplicationStatus.WITHDRAWN || e.getToStatus() == ApplicationStatus.REJECTED
                        || e.getToStatus() == ApplicationStatus.ACCEPTED)).toList();
        List<InterviewDto> iv = interviews.findByApplicationIdOrderByScheduledAtAsc(a.getId()).stream()
                .map(i -> InterviewDto.of(i, false)).toList();
        Long conv = conversations.findByApplicationId(a.getId()).map(c -> c.getId()).orElse(null);
        return new StudentApplicationDetail(views.studentRow(a), a.getCoverLetter(), a.getResumeOriginalFilename(), h, iv, conv);
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
