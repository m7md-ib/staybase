package com.staybase.hotel;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Currency;
import java.util.Locale;

public record Hotel(
        String name,
        String location,
        int stars,
        String email,
        String phone,
        LocalTime checkInTime,
        LocalTime checkOutTime,
        Currency currency,
        BigDecimal taxRate,
        ZoneId timeZone) {

    /** Free changes and cancellations end this long before check-in (D11). */
    private static final Duration NOTICE = Duration.ofHours(24);

    public LocalDate today() {
        return LocalDate.now(timeZone);
    }

    public ZonedDateTime changeDeadline(LocalDate checkIn) {
        return checkIn.atTime(checkInTime).atZone(timeZone).minus(NOTICE);
    }

    /** Decimal places of the hotel currency: 2 for USD, 3 for JOD. */
    public int moneyDigits() {
        return currency.getDefaultFractionDigits();
    }

    /** For example "1,240.50 USD", the same in both languages. */
    public String money(BigDecimal amount) {
        var format = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.ROOT));
        format.setMinimumFractionDigits(moneyDigits());
        format.setMaximumFractionDigits(moneyDigits());
        return format.format(amount) + " " + currency.getCurrencyCode();
    }
}
