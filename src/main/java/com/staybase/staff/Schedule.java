package com.staybase.staff;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** The shifts that start in one week. */
public record Schedule(Week week, List<Shift> shifts) {

    private static final BigDecimal MINUTES = BigDecimal.valueOf(60);

    /** Working hours of one employee, for example 40 or 37.5. */
    public record Hours(String employeeName, BigDecimal hours) {}

    public List<Shift> on(LocalDate day) {
        return shifts.stream().filter(shift -> shift.day().equals(day)).toList();
    }

    public List<Hours> hours() {
        Map<Long, List<Shift>> byEmployee =
                shifts.stream().collect(Collectors.groupingBy(Shift::employeeId, TreeMap::new, Collectors.toList()));
        return byEmployee.values().stream().map(Schedule::hours).toList();
    }

    private static Hours hours(List<Shift> ofOne) {
        long minutes = ofOne.stream()
                .map(Shift::length)
                .reduce(Duration.ZERO, Duration::plus)
                .toMinutes();
        return new Hours(
                ofOne.getFirst().employeeName(),
                BigDecimal.valueOf(minutes)
                        .divide(MINUTES, 1, RoundingMode.HALF_UP)
                        .stripTrailingZeros());
    }
}
