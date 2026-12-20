package com.protectyou.claims;

import static org.assertj.core.api.Assertions.assertThat;

import com.protectyou.claims.domain.ClaimStatus;
import org.junit.jupiter.api.Test;

class ClaimStatusTest {

    @Test
    void happyPathIsAllowed() {
        assertThat(ClaimStatus.NEW.canTransitionTo(ClaimStatus.UNDER_REVIEW)).isTrue();
        assertThat(ClaimStatus.UNDER_REVIEW.canTransitionTo(ClaimStatus.APPROVED)).isTrue();
        assertThat(ClaimStatus.APPROVED.canTransitionTo(ClaimStatus.SETTLED)).isTrue();
        assertThat(ClaimStatus.SETTLED.canTransitionTo(ClaimStatus.CLOSED)).isTrue();
    }

    @Test
    void cannotSkipReviewOrGoBackwardsFromTerminal() {
        assertThat(ClaimStatus.NEW.canTransitionTo(ClaimStatus.APPROVED)).isFalse();
        assertThat(ClaimStatus.NEW.canTransitionTo(ClaimStatus.SETTLED)).isFalse();
        assertThat(ClaimStatus.CLOSED.allowedTargets()).isEmpty();
    }

    @Test
    void deniedClaimsCanBeReopenedForReview() {
        assertThat(ClaimStatus.DENIED.canTransitionTo(ClaimStatus.UNDER_REVIEW)).isTrue();
    }

    @Test
    void closedAndDeniedCarryNoExposure() {
        assertThat(ClaimStatus.CLOSED.carriesExposure()).isFalse();
        assertThat(ClaimStatus.DENIED.carriesExposure()).isFalse();
        assertThat(ClaimStatus.APPROVED.carriesExposure()).isTrue();
    }
}
