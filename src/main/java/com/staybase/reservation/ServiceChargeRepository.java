package com.staybase.reservation;

import com.staybase.reservation.DailyExpenses.Dated;
import com.staybase.reservation.ServiceBill.Charge;
import com.staybase.reservation.ServiceBill.Kind;
import com.staybase.shared.Names;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** What a guest ordered or booked and has to pay for. Free and cancelled things are not on the bill. */
@Repository
class ServiceChargeRepository {

    private final JdbcClient jdbc;

    ServiceChargeRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** The same charges with their day: when an order was sent, in hotel time, or when an activity takes place. */
    List<Dated> daily(Long reservationId, ZoneId zone) {
        return jdbc.sql("""
                        SELECT 'ORDER' AS kind, l.service_request_id AS id, i.id AS item, i.name_en, i.name_ar, l.quantity,
                               l.unit_price, q.created_at AS moment
                        FROM service_request q
                        JOIN service_request_item l ON l.service_request_id = q.id
                        JOIN service_item i ON i.id = l.service_item_id
                        WHERE q.reservation_id = :stay AND q.status <> 'CANCELLED' AND l.unit_price > 0
                        UNION ALL
                        SELECT 'ACTIVITY', b.id, a.id, a.name_en, a.name_ar, b.people, b.unit_price, s.starts_at
                        FROM activity_booking b
                        JOIN activity_session s ON s.id = b.session_id
                        JOIN activity a ON a.id = s.activity_id
                        WHERE b.reservation_id = :stay AND b.status = 'BOOKED' AND b.unit_price > 0
                        ORDER BY kind DESC, moment, id, item
                        """)
                .param("stay", reservationId)
                .query((row, index) -> {
                    Charge charge = charge(row);
                    LocalDateTime moment = row.getObject("moment", LocalDateTime.class);
                    // Orders are stored in UTC, sessions in hotel time.
                    LocalDate day = charge.kind() == Kind.ORDER
                            ? moment.atOffset(ZoneOffset.UTC)
                                    .atZoneSameInstant(zone)
                                    .toLocalDate()
                            : moment.toLocalDate();
                    return new Dated(day, charge);
                })
                .list();
    }

    List<Charge> of(Long reservationId) {
        return jdbc.sql("""
                        SELECT 'ORDER' AS kind, i.id, i.name_en, i.name_ar, SUM(l.quantity) AS quantity, l.unit_price
                        FROM service_request q
                        JOIN service_request_item l ON l.service_request_id = q.id
                        JOIN service_item i ON i.id = l.service_item_id
                        WHERE q.reservation_id = :stay AND q.status <> 'CANCELLED' AND l.unit_price > 0
                        GROUP BY i.id, i.name_en, i.name_ar, l.unit_price
                        UNION ALL
                        SELECT 'ACTIVITY', a.id, a.name_en, a.name_ar, SUM(b.people), b.unit_price
                        FROM activity_booking b
                        JOIN activity_session s ON s.id = b.session_id
                        JOIN activity a ON a.id = s.activity_id
                        WHERE b.reservation_id = :stay AND b.status = 'BOOKED' AND b.unit_price > 0
                        GROUP BY a.id, a.name_en, a.name_ar, b.unit_price
                        ORDER BY kind DESC, id, unit_price
                        """)
                .param("stay", reservationId)
                .query((row, index) -> charge(row))
                .list();
    }

    private static Charge charge(ResultSet row) throws SQLException {
        return new Charge(
                Kind.valueOf(row.getString("kind")),
                new Names(row.getString("name_en"), row.getString("name_ar")),
                row.getInt("quantity"),
                row.getBigDecimal("unit_price"));
    }
}
