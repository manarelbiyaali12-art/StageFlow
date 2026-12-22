package dev.stageflow.application;

import static dev.stageflow.application.ApplicationStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

import dev.stageflow.application.ApplicationStatus.Actor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ApplicationStatusTest {

    @Test
    void recruiterCanShortlistASubmittedApplication() {
        assertThat(SUBMITTED.canTransitionTo(SHORTLISTED, Actor.RECRUITER)).isTrue();
    }

    @Test
    void studentCanOnlyWithdraw() {
        assertThat(SUBMITTED.canTransitionTo(WITHDRAWN, Actor.STUDENT)).isTrue();
        assertThat(SUBMITTED.canTransitionTo(ACCEPTED, Actor.STUDENT)).isFalse();   // cannot accept own application
        assertThat(SHORTLISTED.canTransitionTo(REJECTED, Actor.STUDENT)).isFalse();
    }

    @Test
    void recruiterCannotWithdrawNorJumpToInterviewWithoutScheduling() {
        assertThat(SUBMITTED.canTransitionTo(WITHDRAWN, Actor.RECRUITER)).isFalse();
        assertThat(SHORTLISTED.canTransitionTo(INTERVIEW_SCHEDULED, Actor.RECRUITER)).isFalse();
        assertThat(SHORTLISTED.canTransitionTo(INTERVIEW_SCHEDULED, Actor.SYSTEM)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = {"ACCEPTED", "REJECTED", "WITHDRAWN"})
    void terminalStatesAllowNoTransition(ApplicationStatus terminal) {
        assertThat(terminal.isTerminal()).isTrue();
        for (ApplicationStatus target : values()) {
            assertThat(terminal.canTransitionTo(target, Actor.SYSTEM)).isFalse();
        }
    }

    @Test
    void cannotSkipDirectlyFromSubmittedToAccepted() {
        assertThat(SUBMITTED.canTransitionTo(ACCEPTED, Actor.RECRUITER)).isFalse();
    }
}
