package com.staybase.report;

import com.staybase.payment.PaymentMethod;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** What happened in the hotel day by day (F24). Totals are always the sum of the days shown. */
public record Report(List<Day> days, Map<PaymentMethod, Money> byMethod, Breakdown breakdown) {

    /**
     * @param bookings made on this day and not cancelled since
     * @param rooms how many rooms the hotel had
     * @param booked how many of them were kept for a booking that night
     */
    public record Day(LocalDate date, int bookings, int rooms, int booked, Money money) {

        public BigDecimal occupancy() {
            return percent(booked, rooms);
        }
    }

    /** Money as it moved, tax included. */
    public record Money(BigDecimal received, BigDecimal refunded) {

        static final Money NONE = new Money(BigDecimal.ZERO, BigDecimal.ZERO);

        public BigDecimal net() {
            return received.subtract(refunded);
        }

        Money plus(Money other) {
            return new Money(received.add(other.received), refunded.add(other.refunded));
        }
    }

    public int bookings() {
        return days.stream().mapToInt(Day::bookings).sum();
    }

    public int roomNights() {
        return days.stream().mapToInt(Day::rooms).sum();
    }

    public int bookedNights() {
        return days.stream().mapToInt(Day::booked).sum();
    }

    /** Of all room nights, not the average of the daily rates, which would be wrong when rooms were added. */
    public BigDecimal occupancy() {
        return percent(bookedNights(), roomNights());
    }

    public Money money() {
        return days.stream().map(Day::money).reduce(Money.NONE, Money::plus);
    }

    /** With one decimal; null when there were no rooms. */
    private static BigDecimal percent(int part, int whole) {
        return whole == 0
                ? null
                : BigDecimal.valueOf(part * 100L).divide(BigDecimal.valueOf(whole), 1, RoundingMode.HALF_UP);
    }
}
