package com.staybase.activity;

import com.staybase.shared.Names;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

/** Places of one stay in a session. */
public record ActivityBooking(
        long id,
        long sessionId,
        long reservationId,
        String bookingNumber,
        String roomNumber,
        String guestName,
        Names names,
        LocalDateTime startsAt,
        LocalDateTime endsAt,
        int people,
        BigDecimal unitPrice,
        boolean cancelled) {

    /** Guests give a place back at least this long before the start, so that others can still use it. */
    private static final Duration NOTICE = Duration.ofHours(2);

    public BigDecimal total() {
        return unitPrice.multiply(BigDecimal.valueOf(people));
    }

    /** @param now in hotel time */
    public boolean cancellable(LocalDateTime now, boolean byReception) {
        return !cancelled && now.isBefore(byReception ? startsAt : startsAt.minus(NOTICE));
    }
}
