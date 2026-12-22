package dev.stageflow.internship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import dev.stageflow.shared.exception.BusinessRuleException;
import org.junit.jupiter.api.Test;

class OfferStatusTest {

    private final LocalDate today = LocalDate.of(2026, 11, 27);

    private InternshipOffer offer(LocalDate deadline) {
        InternshipOffer o = new InternshipOffer(null, null);
        o.setDeadline(deadline);
        return o;
    }

    @Test
    void draftCanBePublishedWithFutureDeadline() {
        InternshipOffer o = offer(today.plusDays(10));
        o.transitionTo(OfferStatus.PUBLISHED, today);
        assertThat(o.getStatus()).isEqualTo(OfferStatus.PUBLISHED);
        assertThat(o.getPublishedAt()).isNotNull();
        assertThat(o.isOpenForApplications(today)).isTrue();
    }

    @Test
    void cannotPublishWithPastDeadline() {
        InternshipOffer o = offer(today.minusDays(1));
        assertThatThrownBy(() -> o.transitionTo(OfferStatus.PUBLISHED, today))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("future deadline");
    }

    @Test
    void archivedIsFinalAndDraftCannotBeClosed() {
        assertThat(OfferStatus.ARCHIVED.allowedTargets()).isEmpty();
        assertThat(OfferStatus.DRAFT.canTransitionTo(OfferStatus.CLOSED)).isFalse();
    }

    @Test
    void publishedOfferPastDeadlineIsNotOpen() {
        InternshipOffer o = offer(today.plusDays(1));
        o.transitionTo(OfferStatus.PUBLISHED, today);
        assertThat(o.isOpenForApplications(today.plusDays(2))).isFalse();
    }
}
