package com.staybase.reservation;

import com.staybase.reservation.ServiceBill.Charge;
import com.staybase.shared.Names;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** What a guest ordered and has to pay for. Free and cancelled orders are not on the bill. */
@Repository
class ServiceChargeRepository {

    private final JdbcClient jdbc;

    ServiceChargeRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Charge> of(Long reservationId) {
        return jdbc.sql("""
                        SELECT i.name_en, i.name_ar, SUM(l.quantity) AS quantity, l.unit_price
                        FROM service_request q
                        JOIN service_request_item l ON l.service_request_id = q.id
                        JOIN service_item i ON i.id = l.service_item_id
                        WHERE q.reservation_id = ? AND q.status <> 'CANCELLED' AND l.unit_price > 0
                        GROUP BY i.id, i.name_en, i.name_ar, l.unit_price
                        ORDER BY i.id, l.unit_price
                        """)
                .param(reservationId)
                .query((row, index) -> new Charge(
                        new Names(row.getString("name_en"), row.getString("name_ar")),
                        row.getInt("quantity"),
                        row.getBigDecimal("unit_price")))
                .list();
    }
}
