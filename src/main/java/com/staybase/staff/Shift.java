package com.staybase.staff;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Times are in the time zone of the hotel. */
public record Shift(long id, long employeeId, String employeeName, LocalDateTime startsAt, LocalDateTime endsAt) {

    public LocalDate day() {
        return startsAt.toLocalDate();
    }

    public boolean endsNextDay() {
        return !endsAt.toLocalDate().equals(day());
    }

    public Duration length() {
        return Duration.between(startsAt, endsAt);
    }
}
