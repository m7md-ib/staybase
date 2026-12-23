package com.staybase.room;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * The price of a stay (D2). Each night is rounded to the currency first, and tax is rounded once on the
 * sum, so the lines shown to the guest always add up to the total.
 */
public record StayPrice(List<Night> nights, BigDecimal subtotal, BigDecimal tax, BigDecimal total) {

    /** @param season name of the season that changed this price, or null */
    public record Night(LocalDate date, String season, BigDecimal price) {}

    /** The check-out day is not a night, so it is never charged. */
    public static StayPrice calculate(
            BigDecimal pricePerNight,
            List<SeasonalRate> seasons,
            LocalDate checkIn,
            LocalDate checkOut,
            BigDecimal taxRate,
            int moneyDigits) {
        List<Night> nights = checkIn.datesUntil(checkOut)
                .map(date -> night(date, pricePerNight, seasons, moneyDigits))
                .toList();
        return of(nights, taxRate, moneyDigits);
    }

    /** For nights whose prices are already fixed, such as those of a booking. */
    public static StayPrice of(List<Night> nights, BigDecimal taxRate, int moneyDigits) {
        BigDecimal subtotal =
                round(nights.stream().map(Night::price).reduce(BigDecimal.ZERO, BigDecimal::add), moneyDigits);
        BigDecimal tax = subtotal.multiply(taxRate).setScale(moneyDigits, RoundingMode.HALF_UP);
        return new StayPrice(nights, subtotal, tax, subtotal.add(tax));
    }

    private static Night night(LocalDate date, BigDecimal price, List<SeasonalRate> seasons, int moneyDigits) {
        return seasons.stream()
                .filter(season -> season.covers(date))
                .findFirst()
                .map(season ->
                        new Night(date, season.getName(), round(price.multiply(season.getMultiplier()), moneyDigits)))
                .orElseGet(() -> new Night(date, null, round(price, moneyDigits)));
    }

    private static BigDecimal round(BigDecimal amount, int moneyDigits) {
        return amount.setScale(moneyDigits, RoundingMode.HALF_UP);
    }
}
