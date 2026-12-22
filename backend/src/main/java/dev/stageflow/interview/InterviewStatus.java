package dev.stageflow.interview;

public enum InterviewStatus {
    PROPOSED, CONFIRMED, RESCHEDULE_REQUESTED, CANCELLED, COMPLETED;

    public boolean isActive() { return this == PROPOSED || this == CONFIRMED || this == RESCHEDULE_REQUESTED; }
}
