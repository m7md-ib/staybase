package com.staybase.staff;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.stream.Stream;

/** Seven days from Sunday, the same in both languages so that a shared link shows the same week. */
public record Week(LocalDate first) {

    private static final int DAYS = 7;

    static Week of(LocalDate day) {
        return new Week(day.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)));
    }

    public List<LocalDate> days() {
        return Stream.iterate(first, day -> day.plusDays(1)).limit(DAYS).toList();
    }

    public LocalDate last() {
        return first.plusDays(DAYS - 1);
    }

    public LocalDate previous() {
        return first.minusDays(DAYS);
    }

    public LocalDate next() {
        return first.plusDays(DAYS);
    }
}
