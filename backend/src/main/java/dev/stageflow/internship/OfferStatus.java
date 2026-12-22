package dev.stageflow.internship;

import java.util.EnumSet;
import java.util.Set;

/**
 * Offer lifecycle as a finite state machine. The allowed transitions are the single
 * source of truth for both the API and the UI (which asks the API what is allowed).
 */
public enum OfferStatus {
    DRAFT, PUBLISHED, PAUSED, CLOSED, EXPIRED, ARCHIVED;

    public Set<OfferStatus> allowedTargets() {
        return switch (this) {
            case DRAFT -> EnumSet.of(PUBLISHED, ARCHIVED);
            case PUBLISHED -> EnumSet.of(PAUSED, CLOSED);
            case PAUSED -> EnumSet.of(PUBLISHED, CLOSED);
            case CLOSED -> EnumSet.of(ARCHIVED);
            case EXPIRED -> EnumSet.of(PUBLISHED, ARCHIVED); // re-publish requires a future deadline
            case ARCHIVED -> EnumSet.noneOf(OfferStatus.class);
        };
    }

    public boolean canTransitionTo(OfferStatus target) {
        return allowedTargets().contains(target);
    }

    /** EXPIRED is set by the system only (scheduled job), never chosen by a user. */
    public boolean isUserSelectable() {
        return this != EXPIRED && this != DRAFT;
    }
}
