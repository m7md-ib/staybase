package com.staybase.report;

import com.staybase.hotel.HotelRepository;
import com.staybase.payment.PaymentMethod;
import com.staybase.report.BreakdownRepository.Period;
import com.staybase.report.Report.Day;
import com.staybase.report.Report.Money;
import com.staybase.shared.RuleException;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the figures with plain SQL. Moments are stored in UTC and turned into hotel days here, because MySQL on
 * Windows comes without time zone tables.
 */
@Service
public class ReportService {

    static final int LONGEST_DAYS = 92;
    private static final LocalDate EARLIEST = LocalDate.of(2000, 1, 1);
    private static final LocalDate LATEST = LocalDate.of(2100, 1, 1);

    private final JdbcClient jdbc;
    private final HotelRepository hotels;
    private final BreakdownRepository breakdowns;

    ReportService(JdbcClient jdbc, HotelRepository hotels, BreakdownRepository breakdowns) {
        this.jdbc = jdbc;
        this.hotels = hotels;
        this.breakdowns = breakdowns;
    }

    /** Both days are included. All figures come from one moment, even while guests book. */
    @Transactional(readOnly = true)
    public Report between(LocalDate from, LocalDate to) {
        if (from.isBefore(EARLIEST) || from.isAfter(LATEST)) {
            throw new RuleException("from", "report.date");
        }
        if (to.isBefore(from)) {
            throw new RuleException("to", "report.order");
        }
        if (ChronoUnit.DAYS.between(from, to) >= LONGEST_DAYS) {
            throw new RuleException("to", "report.long");
        }
        ZoneId zone = hotels.get().timeZone();
        LocalDateTime start = utc(from, zone);
        LocalDateTime end = utc(to.plusDays(1), zone);

        Map<LocalDate, Integer> bookings = new HashMap<>();
        jdbc.sql("""
                        SELECT created_at FROM reservation
                        WHERE status IN ('CONFIRMED', 'CHECKED_IN', 'CHECKED_OUT', 'NO_SHOW')
                          AND created_at >= ? AND created_at < ?
                        """).params(start, end).query(row -> {
            bookings.merge(day(row, zone), 1, Integer::sum);
        });

        Map<LocalDate, Integer> booked = new HashMap<>();
        jdbc.sql("""
                        SELECT n.stay_date, COUNT(*) AS rooms
                        FROM reservation_night n JOIN reservation r ON r.id = n.reservation_id
                        WHERE n.blocks_room = 1 AND r.status IN ('CONFIRMED', 'CHECKED_IN', 'CHECKED_OUT')
                          AND n.stay_date BETWEEN ? AND ?
                        GROUP BY n.stay_date
                        """).params(from, to).query(row -> {
            booked.put(row.getObject("stay_date", LocalDate.class), row.getInt("rooms"));
        });

        List<LocalDate> roomsSince = jdbc.sql("SELECT created_at FROM room")
                .query((row, index) -> day(row, zone))
                .list();

        Map<LocalDate, Money> money = new HashMap<>();
        Map<PaymentMethod, Money> byMethod = new EnumMap<>(PaymentMethod.class);
        jdbc.sql("""
                        SELECT kind, method, amount, created_at FROM payment
                        WHERE status = 'SUCCEEDED' AND created_at >= ? AND created_at < ?
                        """).params(start, end).query(row -> {
            BigDecimal amount = row.getBigDecimal("amount");
            var moved = "REFUND".equals(row.getString("kind"))
                    ? new Money(BigDecimal.ZERO, amount)
                    : new Money(amount, BigDecimal.ZERO);
            money.merge(day(row, zone), moved, Money::plus);
            byMethod.merge(PaymentMethod.valueOf(row.getString("method")), moved, Money::plus);
        });

        List<Day> days = from.datesUntil(to.plusDays(1))
                .map(date -> new Day(
                        date,
                        bookings.getOrDefault(date, 0),
                        (int) roomsSince.stream()
                                .filter(since -> !since.isAfter(date))
                                .count(),
                        booked.getOrDefault(date, 0),
                        money.getOrDefault(date, Money.NONE)))
                .toList();
        return new Report(days, byMethod, breakdowns.of(new Period(from, to.plusDays(1), start, end)));
    }

    private static LocalDateTime utc(LocalDate day, ZoneId zone) {
        return LocalDateTime.ofInstant(day.atStartOfDay(zone).toInstant(), ZoneOffset.UTC);
    }

    private static LocalDate day(ResultSet row, ZoneId zone) throws SQLException {
        return row.getObject("created_at", LocalDateTime.class)
                .atOffset(ZoneOffset.UTC)
                .atZoneSameInstant(zone)
                .toLocalDate();
    }
}
