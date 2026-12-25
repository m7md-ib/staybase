package com.staybase.reservation;

import com.staybase.reservation.ServiceBill.Charge;
import com.staybase.room.StayPrice.Night;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/**
 * What a stay costs, day by day. The same amounts as on the bill, only sorted differently, so both have one total.
 * As on the bill, tax is rounded once on the sums and not for each day.
 */
public record DailyExpenses(List<Day> days, BigDecimal subtotal, BigDecimal tax, BigDecimal total) {

    /**
     * @param night price of the night that starts on this day; null on the day of leaving
     * @param charges orders sent, and activities that take place, on this day
     * @param total before tax
     */
    public record Day(LocalDate date, BigDecimal night, List<Charge> charges, BigDecimal total) {}

    record Dated(LocalDate day, Charge charge) {}

    static DailyExpenses of(BookingDetails booking, List<Dated> charges, int moneyDigits) {
        var nights = new TreeMap<LocalDate, BigDecimal>();
        for (Night night : booking.price().nights()) {
            nights.put(night.date(), night.price());
        }
        var extras = new TreeMap<LocalDate, List<Charge>>();
        nights.keySet().forEach(date -> extras.put(date, new ArrayList<>()));
        charges.forEach(dated ->
                extras.computeIfAbsent(dated.day(), day -> new ArrayList<>()).add(dated.charge()));
        List<Day> days = extras.entrySet().stream()
                .map(day -> {
                    BigDecimal night = nights.get(day.getKey());
                    BigDecimal total = day.getValue().stream()
                            .map(Charge::total)
                            .reduce(night == null ? BigDecimal.ZERO : night, BigDecimal::add)
                            .setScale(moneyDigits, RoundingMode.HALF_UP);
                    return new Day(day.getKey(), night, day.getValue(), total);
                })
                .toList();
        return new DailyExpenses(
                days,
                booking.price().subtotal().add(booking.services().subtotal()),
                booking.price().tax().add(booking.services().tax()),
                booking.price().total().add(booking.services().total()));
    }
}
