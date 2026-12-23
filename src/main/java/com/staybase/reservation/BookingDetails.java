package com.staybase.reservation;

import com.staybase.room.StayPrice;
import java.math.BigDecimal;
import java.time.ZonedDateTime;

/** @param changeDeadline last moment to change or cancel, in hotel time */
public record BookingDetails(Reservation reservation, StayPrice price, ZonedDateTime changeDeadline) {

    public boolean beforeDeadline() {
        return ZonedDateTime.now(changeDeadline.getZone()).isBefore(changeDeadline);
    }

    /** When an unpaid online booking loses its room, in hotel time; null for others. */
    public ZonedDateTime holdEnd() {
        return reservation.getHoldExpiresAt() == null
                ? null
                : reservation.getHoldExpiresAt().atZone(changeDeadline.getZone());
    }

    /** The booking still stands, so its price can be paid. */
    public boolean payable() {
        return switch (reservation.getStatus()) {
            case PENDING_PAYMENT, CONFIRMED, CHECKED_IN -> true;
            default -> false;
        };
    }

    /** Nothing is kept after a cancellation in time or an expired hold (D9, D11). */
    public BigDecimal amountDue() {
        boolean free = reservation.getStatus() == ReservationStatus.EXPIRED
                || reservation.getStatus() == ReservationStatus.CANCELLED
                        && reservation.getCancelledAt().isBefore(changeDeadline.toInstant());
        return free ? BigDecimal.ZERO : price.total();
    }

    public boolean changeable() {
        return reservation.getStatus() == ReservationStatus.CONFIRMED && beforeDeadline();
    }

    /** Reception may also cancel late, without a refund, so the room can be sold again (D11). */
    public boolean cancellable(boolean byReception) {
        return reservation.getStatus() == ReservationStatus.PENDING_PAYMENT
                || reservation.getStatus() == ReservationStatus.CONFIRMED && (byReception || beforeDeadline());
    }
}
