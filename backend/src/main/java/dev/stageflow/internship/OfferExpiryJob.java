package dev.stageflow.internship;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Moves offers past their deadline to EXPIRED. Applications are refused anyway (deadline check). */
@Component
public class OfferExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(OfferExpiryJob.class);

    private final InternshipOfferRepository offers;
    private final Clock clock;
    private final org.springframework.context.ApplicationEventPublisher events;

    public OfferExpiryJob(InternshipOfferRepository offers, Clock clock, org.springframework.context.ApplicationEventPublisher events) {
        this.offers = offers;
        this.clock = clock;
        this.events = events;
    }

    @Scheduled(initialDelayString = "PT30S", fixedDelayString = "PT1H")
    @Transactional
    public void expireOverdueOffers() {
        int n = offers.expireOverdue(List.of(OfferStatus.PUBLISHED, OfferStatus.PAUSED), LocalDate.now(clock));
        if (n > 0) {
            events.publishEvent(new OfferChanged());
            log.info("Expired {} overdue offer(s)", n);
        }
    }
}
