package com.staybase.reservation;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Emails waiting to be sent. They are written in the booking's own transaction, so a mail outage never
 * blocks a booking and never loses its email.
 */
@Repository
class BookingEmailQueue {

    private static final int MOST_ATTEMPTS = 8;

    enum Kind {
        CONFIRMED,
        CHANGED,
        CANCELLED
    }

    /** @param language of the guest's account, or null when the guest has none */
    record Waiting(long id, String bookingNumber, Kind kind, String language) {}

    private final JdbcClient jdbc;

    BookingEmailQueue(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void add(Long reservationId, Kind kind) {
        jdbc.sql("INSERT INTO booking_email (reservation_id, kind, next_attempt_at)"
                        + " VALUES (?, ?, UTC_TIMESTAMP(6))")
                .params(reservationId, kind.name())
                .update();
    }

    List<Waiting> due() {
        return jdbc.sql("""
                        SELECT e.id, r.booking_number, e.kind, u.language
                        FROM booking_email e
                        JOIN reservation r ON r.id = e.reservation_id
                        JOIN guest g ON g.id = r.guest_id
                        LEFT JOIN app_user u ON u.id = g.user_id
                        WHERE e.status = 'PENDING' AND e.next_attempt_at <= UTC_TIMESTAMP(6)
                        ORDER BY e.id LIMIT 50
                        """)
                .query((row, index) -> new Waiting(
                        row.getLong("id"),
                        row.getString("booking_number"),
                        Kind.valueOf(row.getString("kind")),
                        row.getString("language")))
                .list();
    }

    void sent(long id) {
        jdbc.sql("UPDATE booking_email SET status = 'SENT', attempts = attempts + 1, sent_at = UTC_TIMESTAMP(6)"
                        + " WHERE id = ?")
                .param(id)
                .update();
    }

    /** Waits one minute longer after each failure. MySQL assigns in order, so attempts must come last. */
    void failed(long id) {
        jdbc.sql("""
                        UPDATE booking_email
                        SET status = IF(attempts + 1 >= ?, 'FAILED', 'PENDING'),
                            next_attempt_at = UTC_TIMESTAMP(6) + INTERVAL (attempts + 1) MINUTE,
                            attempts = attempts + 1
                        WHERE id = ?
                        """).params(MOST_ATTEMPTS, id).update();
    }
}
