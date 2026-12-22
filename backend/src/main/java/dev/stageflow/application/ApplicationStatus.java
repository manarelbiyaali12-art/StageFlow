package dev.stageflow.application;

import java.util.EnumSet;
import java.util.Set;

/**
 * Application state machine (see docs/uml/state-application.puml).
 * Who may trigger a transition is encoded here too: students can only withdraw,
 * recruiters can never withdraw on behalf of a student.
 */
public enum ApplicationStatus {
    SUBMITTED, UNDER_REVIEW, SHORTLISTED, INTERVIEW_SCHEDULED, ACCEPTED, REJECTED, WITHDRAWN;

    public enum Actor { STUDENT, RECRUITER, SYSTEM }

    public Set<ApplicationStatus> allowedTargets() {
        return switch (this) {
            case SUBMITTED -> EnumSet.of(UNDER_REVIEW, SHORTLISTED, REJECTED, WITHDRAWN);
            case UNDER_REVIEW -> EnumSet.of(SHORTLISTED, REJECTED, WITHDRAWN);
            case SHORTLISTED -> EnumSet.of(UNDER_REVIEW, INTERVIEW_SCHEDULED, ACCEPTED, REJECTED, WITHDRAWN);
            case INTERVIEW_SCHEDULED -> EnumSet.of(SHORTLISTED, ACCEPTED, REJECTED, WITHDRAWN);
            case ACCEPTED, REJECTED, WITHDRAWN -> EnumSet.noneOf(ApplicationStatus.class);
        };
    }

    public boolean isTerminal() {
        return allowedTargets().isEmpty();
    }

    public boolean canTransitionTo(ApplicationStatus target, Actor actor) {
        if (!allowedTargets().contains(target)) return false;
        return switch (actor) {
            case STUDENT -> target == WITHDRAWN;
            // INTERVIEW_SCHEDULED is reached by scheduling an interview (SYSTEM), not by a plain status change.
            case RECRUITER -> target != WITHDRAWN && target != INTERVIEW_SCHEDULED;
            case SYSTEM -> true;
        };
    }

    /** Recruiter-reachable targets from this state (used by the Kanban to validate drops). */
    public Set<ApplicationStatus> recruiterTargets() {
        Set<ApplicationStatus> s = EnumSet.noneOf(ApplicationStatus.class);
        for (ApplicationStatus t : allowedTargets()) {
            if (t != WITHDRAWN) s.add(t); // INTERVIEW_SCHEDULED is offered via the scheduling dialog
        }
        return s;
    }
}
