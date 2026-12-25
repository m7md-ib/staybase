package com.staybase.review;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class ReviewRepository {

    private static final int LATEST = 50;

    private final JdbcClient jdbc;

    ReviewRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void add(long reservationId, ReviewForm form) {
        jdbc.sql("""
                        INSERT INTO review (reservation_id, rating, comment, created_at)
                        VALUES (?, ?, ?, UTC_TIMESTAMP(6))
                        """).params(reservationId, form.getRating(), form.getComment()).update();
    }

    Optional<Review> ofReservation(long reservationId) {
        return find("WHERE v.reservation_id = ?", reservationId).stream().findFirst();
    }

    List<Review> ofGuest(long guestId) {
        return find("WHERE r.guest_id = ?", guestId);
    }

    List<Review> latest() {
        return find("ORDER BY v.created_at DESC, v.reservation_id DESC LIMIT ?", LATEST);
    }

    ReviewSummary summary() {
        return jdbc.sql("SELECT COUNT(*) AS reviews, COALESCE(AVG(rating), 0) AS average FROM review")
                .query((row, index) ->
                        new ReviewSummary(row.getInt("reviews"), new BigDecimal(row.getString("average"))))
                .single();
    }

    /** @param rest always a constant from this class */
    private List<Review> find(String rest, long value) {
        return jdbc.sql("""
                        SELECT v.reservation_id, r.booking_number, g.full_name, v.rating, v.comment, v.created_at
                        FROM review v
                        JOIN reservation r ON r.id = v.reservation_id
                        JOIN guest g ON g.id = r.guest_id
                        """ + rest)
                .param(value)
                .query((row, index) -> new Review(
                        row.getLong("reservation_id"),
                        row.getString("booking_number"),
                        row.getString("full_name"),
                        row.getInt("rating"),
                        row.getString("comment"),
                        row.getObject("created_at", LocalDateTime.class).toInstant(ZoneOffset.UTC)))
                .list();
    }
}
