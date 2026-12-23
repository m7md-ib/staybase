package com.staybase.reservation;

import com.staybase.room.StayPrice;
import java.time.ZonedDateTime;

/** @param changeDeadline last moment to change or cancel, in hotel time */
public record BookingDetails(Reservation reservation, StayPrice price, ZonedDateTime changeDeadline) {

    public boolean beforeDeadline() {
        return ZonedDateTime.now(changeDeadline.getZone()).isBefore(changeDeadline);
    }

    public boolean changeable() {
        return reservation.getStatus() == ReservationStatus.CONFIRMED && beforeDeadline();
    }

    /** Reception may also cancel late, without a refund, so the room can be sold again (D11). */
    public boolean cancellable(boolean byReception) {
        return reservation.getStatus() == ReservationStatus.CONFIRMED && (byReception || beforeDeadline());
    }
}
