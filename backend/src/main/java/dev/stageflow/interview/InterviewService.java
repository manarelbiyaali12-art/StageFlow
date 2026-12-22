package dev.stageflow.interview;

import java.util.List;

import dev.stageflow.application.*;
import dev.stageflow.application.ApplicationStatus.Actor;
import dev.stageflow.company.CompanyMember;
import dev.stageflow.company.CompanyMemberRepository;
import dev.stageflow.company.RecruiterContext;
import dev.stageflow.interview.InterviewDtos.InterviewDto;
import dev.stageflow.interview.InterviewDtos.ScheduleRequest;
import dev.stageflow.notification.NotificationService;
import dev.stageflow.notification.NotificationType;
import dev.stageflow.shared.exception.BusinessRuleException;
import dev.stageflow.shared.exception.NotFoundException;
import dev.stageflow.student.StudentProfileLoader;
import dev.stageflow.user.User;
import dev.stageflow.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InterviewService {

    private final InterviewRepository interviews;
    private final RecruiterApplicationService recruiterApps;
    private final StudentApplicationService studentApps;
    private final ApplicationStatusHistoryRepository history;
    private final RecruiterContext recruiter;
    private final CompanyMemberRepository members;
    private final StudentProfileLoader profiles;
    private final UserRepository users;
    private final NotificationService notifications;

    public InterviewService(InterviewRepository interviews, RecruiterApplicationService recruiterApps,
                            StudentApplicationService studentApps, ApplicationStatusHistoryRepository history,
                            RecruiterContext recruiter, CompanyMemberRepository members, StudentProfileLoader profiles,
                            UserRepository users, NotificationService notifications) {
        this.interviews = interviews;
        this.recruiterApps = recruiterApps;
        this.studentApps = studentApps;
        this.history = history;
        this.recruiter = recruiter;
        this.members = members;
        this.profiles = profiles;
        this.users = users;
        this.notifications = notifications;
    }

    // ------------------------------- recruiter -------------------------------

    @Transactional
    public InterviewDto schedule(Long userId, Long applicationId, ScheduleRequest r) {
        Application a = recruiterApps.owned(userId, applicationId);
        if (a.getStatus() != ApplicationStatus.SHORTLISTED && a.getStatus() != ApplicationStatus.INTERVIEW_SCHEDULED) {
            throw new BusinessRuleException("not-shortlisted", "Shortlist the candidate before scheduling an interview.");
        }
        validateLocation(r);
        User actor = users.getReferenceById(userId);
        Interview i = new Interview(a, actor);
        applyFields(i, r);
        interviews.save(i);
        if (a.getStatus() == ApplicationStatus.SHORTLISTED) {
            ApplicationStatus from = a.transitionTo(ApplicationStatus.INTERVIEW_SCHEDULED, Actor.SYSTEM);
            history.save(new ApplicationStatusHistory(a, from, ApplicationStatus.INTERVIEW_SCHEDULED, actor, "Interview proposed"));
        }
        notifications.notify(a.getStudent().getUser(), NotificationType.INTERVIEW_SCHEDULED,
                "Interview invitation: " + a.getOffer().getTitle(),
                a.getOffer().getCompany().getName() + " invited you to an interview. Please confirm.", "/student/interviews");
        return InterviewDto.of(i, true);
    }

    @Transactional
    public InterviewDto update(Long userId, Long interviewId, ScheduleRequest r) {
        Interview i = ownedByRecruiter(userId, interviewId);
        i.requireActive();
        validateLocation(r);
        boolean timeChanged = !i.getScheduledAt().equals(r.scheduledAt());
        applyFields(i, r);
        if (timeChanged) {
            i.setStatus(InterviewStatus.PROPOSED);
            i.setStudentMessage(null);
        }
        notifications.notify(i.getApplication().getStudent().getUser(), NotificationType.INTERVIEW_UPDATED,
                "Interview updated", "Details of your interview for " + i.getApplication().getOffer().getTitle() + " changed.",
                "/student/interviews");
        return InterviewDto.of(i, true);
    }

    @Transactional
    public InterviewDto cancel(Long userId, Long interviewId, String reason) {
        Interview i = ownedByRecruiter(userId, interviewId);
        i.requireActive();
        i.setStatus(InterviewStatus.CANCELLED);
        Application a = i.getApplication();
        boolean anyActive = interviews.findByApplicationIdOrderByScheduledAtAsc(a.getId()).stream()
                .anyMatch(x -> !x.getId().equals(i.getId()) && x.getStatus().isActive());
        if (!anyActive && a.getStatus() == ApplicationStatus.INTERVIEW_SCHEDULED) {
            ApplicationStatus from = a.transitionTo(ApplicationStatus.SHORTLISTED, Actor.SYSTEM);
            history.save(new ApplicationStatusHistory(a, from, ApplicationStatus.SHORTLISTED, users.getReferenceById(userId), "Interview cancelled"));
        }
        notifications.notify(a.getStudent().getUser(), NotificationType.INTERVIEW_CANCELLED, "Interview cancelled",
                (reason == null || reason.isBlank() ? "Your interview for " + a.getOffer().getTitle() + " was cancelled." : reason),
                "/student/interviews");
        return InterviewDto.of(i, true);
    }

    @Transactional
    public InterviewDto complete(Long userId, Long interviewId) {
        Interview i = ownedByRecruiter(userId, interviewId);
        i.requireActive();
        i.setStatus(InterviewStatus.COMPLETED);
        return InterviewDto.of(i, true);
    }

    @Transactional(readOnly = true)
    public List<InterviewDto> forRecruiter(Long userId) {
        return interviews.findForCompany(recruiter.companyId(userId)).stream().map(i -> InterviewDto.of(i, true)).toList();
    }

    // -------------------------------- student --------------------------------

    @Transactional(readOnly = true)
    public List<InterviewDto> forStudent(Long userId) {
        return interviews.findForStudent(profiles.basic(userId).getId()).stream().map(i -> InterviewDto.of(i, false)).toList();
    }

    @Transactional
    public InterviewDto confirm(Long userId, Long interviewId) {
        Interview i = ownedByStudent(userId, interviewId);
        i.requireActive();
        i.setStatus(InterviewStatus.CONFIRMED);
        notifyRecruiter(i, NotificationType.INTERVIEW_CONFIRMED, "Interview confirmed",
                i.getApplication().getStudent().getUser().getFullName() + " confirmed the interview.");
        return InterviewDto.of(i, false);
    }

    @Transactional
    public InterviewDto requestReschedule(Long userId, Long interviewId, String message) {
        Interview i = ownedByStudent(userId, interviewId);
        i.requireActive();
        i.setStatus(InterviewStatus.RESCHEDULE_REQUESTED);
        i.setStudentMessage(message == null ? null : message.trim());
        notifyRecruiter(i, NotificationType.INTERVIEW_RESCHEDULE_REQUESTED, "Reschedule requested",
                i.getApplication().getStudent().getUser().getFullName() + ": " + (message == null ? "please propose another slot." : message));
        return InterviewDto.of(i, false);
    }

    // --------------------------------- helpers -------------------------------

    private void notifyRecruiter(Interview i, NotificationType type, String title, String body) {
        List<User> team = members.findByCompanyId(i.getApplication().getOffer().getCompany().getId()).stream().map(CompanyMember::getUser).toList();
        notifications.notifyAll(team, type, title, body, "/recruiter/interviews");
    }

    private Interview ownedByRecruiter(Long userId, Long id) {
        Interview i = interviews.findDetailedById(id).orElseThrow(() -> new NotFoundException("Interview not found."));
        recruiterApps.owned(userId, i.getApplication().getId());
        return i;
    }

    private Interview ownedByStudent(Long userId, Long id) {
        Interview i = interviews.findDetailedById(id).orElseThrow(() -> new NotFoundException("Interview not found."));
        studentApps.owned(userId, i.getApplication().getId());
        return i;
    }

    private static void validateLocation(ScheduleRequest r) {
        if (r.mode() == InterviewMode.ONLINE && (r.meetingUrl() == null || r.meetingUrl().isBlank())) {
            throw new BusinessRuleException("meeting-url-required", "An online interview needs a meeting link.");
        }
        if (r.mode() == InterviewMode.ONSITE && (r.location() == null || r.location().isBlank())) {
            throw new BusinessRuleException("location-required", "An on-site interview needs an address.");
        }
    }

    private static void applyFields(Interview i, ScheduleRequest r) {
        i.setScheduledAt(r.scheduledAt());
        i.setDurationMinutes(r.durationMinutes());
        i.setMode(r.mode());
        i.setLocation(r.location());
        i.setMeetingUrl(r.meetingUrl() == null || r.meetingUrl().isBlank() ? null : r.meetingUrl());
        i.setInstructions(r.instructions());
        i.setInternalNotes(r.internalNotes());
    }
}
