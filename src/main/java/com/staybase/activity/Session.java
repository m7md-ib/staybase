package com.staybase.activity;

import com.staybase.shared.Names;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One time an activity takes place, in hotel time.
 *
 * @param open false when it takes no new bookings
 */
public record Session(
        long id,
        long activityId,
        Names names,
        Names details,
        BigDecimal price,
        LocalDateTime startsAt,
        LocalDateTime endsAt,
        int capacity,
        int taken,
        boolean open) {

    public int left() {
        return Math.max(capacity - taken, 0);
    }

    public LocalDate day() {
        return startsAt.toLocalDate();
    }
}
