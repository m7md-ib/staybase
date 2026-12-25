package com.staybase.report;

import com.staybase.report.Breakdown.Country;
import com.staybase.report.Breakdown.RoomSales;
import com.staybase.report.Breakdown.Sold;
import com.staybase.report.Breakdown.Source;
import com.staybase.report.Breakdown.Work;
import com.staybase.shared.Names;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Nights, shifts and sessions are in hotel days; other moments are in UTC, so both forms of the period are needed. */
@Repository
class BreakdownRepository {

    /**
     * @param before the day after the last one
     * @param startUtc {@code from} as a moment, and {@code endUtc} the same for {@code before}
     */
    record Period(LocalDate from, LocalDate before, LocalDateTime startUtc, LocalDateTime endUtc) {}

    private record Rating(BigDecimal average, int count) {}

    private record Arrivals(int stays, int people) {}

    private final JdbcClient jdbc;

    BreakdownRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Breakdown of(Period period) {
        Arrivals arrivals = arrivals(period);
        Rating rating = rating(period);
        return new Breakdown(
                rooms(period),
                sold(period),
                arrivals.stays(),
                arrivals.people(),
                countries(period),
                rating.average(),
                rating.count(),
                work(period));
    }

    /** A guest who did not come, or left early, still pays for the nights. */
    private List<RoomSales> rooms(Period period) {
        return query("""
                        SELECT t.name_en, t.name_ar, COUNT(*) AS nights, SUM(n.price) AS sales
                        FROM reservation_night n
                        JOIN reservation r ON r.id = n.reservation_id
                        JOIN room ON room.id = n.room_id
                        JOIN room_type t ON t.id = room.room_type_id
                        WHERE r.status IN ('CONFIRMED', 'CHECKED_IN', 'CHECKED_OUT', 'NO_SHOW')
                          AND n.stay_date >= :from AND n.stay_date < :before
                        GROUP BY t.id, t.name_en, t.name_ar
                        ORDER BY sales DESC, t.id
                        """, period)
                .query((row, index) -> new RoomSales(names(row), row.getInt("nights"), row.getBigDecimal("sales")))
                .list();
    }

    private List<Sold> sold(Period period) {
        return query("""
                        SELECT IF(i.category = 'FOOD', 'FOOD', 'SERVICES') AS source, i.id, i.name_en, i.name_ar,
                               SUM(l.quantity) AS quantity, SUM(l.quantity * l.unit_price) AS sales
                        FROM service_request q
                        JOIN service_request_item l ON l.service_request_id = q.id
                        JOIN service_item i ON i.id = l.service_item_id
                        WHERE q.status <> 'CANCELLED' AND q.created_at >= :start AND q.created_at < :end
                        GROUP BY i.id, i.category, i.name_en, i.name_ar
                        UNION ALL
                        SELECT 'ACTIVITIES', a.id, a.name_en, a.name_ar, SUM(b.people), SUM(b.people * b.unit_price)
                        FROM activity_booking b
                        JOIN activity_session s ON s.id = b.session_id
                        JOIN activity a ON a.id = s.activity_id
                        WHERE b.status = 'BOOKED' AND s.starts_at >= :from AND s.starts_at < :before
                        GROUP BY a.id, a.name_en, a.name_ar
                        ORDER BY source, id
                        """, period)
                .query((row, index) -> new Sold(
                        Source.valueOf(row.getString("source")),
                        names(row),
                        row.getInt("quantity"),
                        row.getBigDecimal("sales")))
                .list();
    }

    private Arrivals arrivals(Period period) {
        return query("""
                        SELECT COUNT(*) AS stays, COALESCE(SUM(guest_count), 0) AS people FROM reservation
                        WHERE checked_in_at >= :start AND checked_in_at < :end
                        """, period)
                .query((row, index) -> new Arrivals(row.getInt("stays"), row.getInt("people")))
                .single();
    }

    private List<Country> countries(Period period) {
        return query("""
                        SELECT g.nationality, COUNT(*) AS stays
                        FROM reservation r JOIN guest g ON g.id = r.guest_id
                        WHERE r.checked_in_at >= :start AND r.checked_in_at < :end
                        GROUP BY g.nationality
                        ORDER BY g.nationality IS NULL, stays DESC, g.nationality
                        """, period)
                .query((row, index) -> new Country(row.getString("nationality"), row.getInt("stays")))
                .list();
    }

    private Rating rating(Period period) {
        return query("""
                        SELECT ROUND(AVG(rating), 1) AS average, COUNT(*) AS reviews FROM review
                        WHERE created_at >= :start AND created_at < :end
                        """, period)
                .query((row, index) -> new Rating(row.getBigDecimal("average"), row.getInt("reviews")))
                .single();
    }

    /** Employees with nothing in the period are left out. A shift belongs to the day it starts. */
    private List<Work> work(Period period) {
        return query("""
                        SELECT * FROM (
                          SELECT e.user_id, e.first_name, e.last_name,
                            (SELECT ROUND(COALESCE(SUM(TIMESTAMPDIFF(MINUTE, s.starts_at, s.ends_at)), 0) / 60, 1)
                             FROM work_shift s
                             WHERE s.employee_id = e.user_id AND s.starts_at >= :from AND s.starts_at < :before) AS hours,
                            (SELECT COUNT(*) FROM staff_task t
                             WHERE t.employee_id = e.user_id AND t.done_at >= :start AND t.done_at < :end) AS tasks,
                            (SELECT ROUND(AVG(v.rating), 1) FROM evaluation v
                             WHERE v.employee_id = e.user_id AND v.evaluated_on >= :from AND v.evaluated_on < :before)
                              AS rating
                          FROM employee e) work
                        WHERE hours > 0 OR tasks > 0 OR rating IS NOT NULL
                        ORDER BY first_name, last_name, user_id
                        """, period)
                .query((row, index) -> new Work(
                        row.getString("first_name") + " " + row.getString("last_name"),
                        row.getBigDecimal("hours"),
                        row.getInt("tasks"),
                        row.getBigDecimal("rating")))
                .list();
    }

    private JdbcClient.StatementSpec query(String sql, Period period) {
        return jdbc.sql(sql)
                .param("from", period.from())
                .param("before", period.before())
                .param("start", period.startUtc())
                .param("end", period.endUtc());
    }

    private static Names names(ResultSet row) throws SQLException {
        return new Names(row.getString("name_en"), row.getString("name_ar"));
    }
}
