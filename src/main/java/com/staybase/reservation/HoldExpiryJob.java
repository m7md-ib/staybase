package com.staybase.reservation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Frees rooms whose online booking was not paid in time (D9). */
@Component
class HoldExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(HoldExpiryJob.class);

    private final ReservationService reservations;

    HoldExpiryJob(ReservationService reservations) {
        this.reservations = reservations;
    }

    @Scheduled(
            initialDelayString = "${staybase.hold-check-interval}",
            fixedDelayString = "${staybase.hold-check-interval}")
    void expireEndedHolds() {
        for (Long id : reservations.endedHolds()) {
            try {
                reservations.expireHold(id);
            } catch (RuntimeException e) {
                log.error("Hold of reservation {} could not be ended", id, e);
            }
        }
    }
}
