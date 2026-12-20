package com.protectyou.claims.domain;

import java.util.EnumSet;
import java.util.Set;

/** Claim lifecycle. The transition table is the single source of truth for allowed moves. */
public enum ClaimStatus {
    NEW, UNDER_REVIEW, INFO_REQUESTED, APPROVED, SETTLED, DENIED, CLOSED;

    public Set<ClaimStatus> allowedTargets() {
        return switch (this) {
            case NEW -> EnumSet.of(UNDER_REVIEW, DENIED);
            case UNDER_REVIEW -> EnumSet.of(INFO_REQUESTED, APPROVED, DENIED);
            case INFO_REQUESTED -> EnumSet.of(UNDER_REVIEW, DENIED);
            case APPROVED -> EnumSet.of(SETTLED, UNDER_REVIEW);
            case SETTLED -> EnumSet.of(CLOSED);
            case DENIED -> EnumSet.of(UNDER_REVIEW, CLOSED);
            case CLOSED -> EnumSet.noneOf(ClaimStatus.class);
        };
    }

    public boolean canTransitionTo(ClaimStatus target) {
        return allowedTargets().contains(target);
    }

    /** Statuses in which the claim carries liability exposure. */
    public boolean carriesExposure() {
        return this != CLOSED && this != DENIED;
    }

    /** Statuses still waiting on adjuster action; these are subject to the SLA clock. */
    public boolean isSlaTracked() {
        return this == NEW || this == UNDER_REVIEW || this == INFO_REQUESTED;
    }

    public static final Set<ClaimStatus> EXPOSURE_STATUSES = EnumSet.of(NEW, UNDER_REVIEW, INFO_REQUESTED, APPROVED, SETTLED);
    public static final Set<ClaimStatus> SLA_STATUSES = EnumSet.of(NEW, UNDER_REVIEW, INFO_REQUESTED);
}
