package com.staybase.activity;

import com.staybase.activity.Activity.Kind;
import com.staybase.shared.Names;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class ActivityRepository {

    private final JdbcClient jdbc;

    ActivityRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Activity> all() {
        return jdbc.sql("SELECT * FROM activity ORDER BY kind, id")
                .query((row, index) -> new Activity(
                        row.getLong("id"),
                        Kind.valueOf(row.getString("kind")),
                        names(row),
                        details(row),
                        row.getBigDecimal("price"),
                        row.getBoolean("active")))
                .list();
    }

    void add(ActivityForm form) {
        jdbc.sql("""
                        INSERT INTO activity (kind, name_en, name_ar, description_en, description_ar, price)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """)
                .params(
                        form.getKind().name(),
                        form.getNameEn(),
                        form.getNameAr(),
                        form.getDetailsEn(),
                        form.getDetailsAr(),
                        form.getPrice())
                .update();
    }

    void update(Long id, ActivityForm form) {
        jdbc.sql("""
                        UPDATE activity SET kind = ?, name_en = ?, name_ar = ?, description_en = ?,
                            description_ar = ?, price = ?
                        WHERE id = ?
                        """)
                .params(
                        form.getKind().name(),
                        form.getNameEn(),
                        form.getNameAr(),
                        form.getDetailsEn(),
                        form.getDetailsAr(),
                        form.getPrice(),
                        id)
                .update();
    }

    void setActive(Long id, boolean active) {
        jdbc.sql("UPDATE activity SET active = ? WHERE id = ?")
                .params(active, id)
                .update();
    }

    void addSession(Long activityId, LocalDateTime start, LocalDateTime end, int capacity) {
        jdbc.sql("INSERT INTO activity_session (activity_id, starts_at, ends_at, capacity) VALUES (?, ?, ?, ?)")
                .params(activityId, start, end, capacity)
                .update();
    }

    /** @return false when this activity has no such session */
    boolean setOpen(Long activityId, long sessionId, boolean open) {
        return jdbc.sql("SELECT COUNT(*) FROM activity_session WHERE id = ? AND activity_id = ?")
                                .params(sessionId, activityId)
                                .query(Integer.class)
                                .single()
                        > 0
                && jdbc.sql("UPDATE activity_session SET open = ? WHERE id = ?")
                                .params(open, sessionId)
                                .update()
                        >= 0;
    }

    List<Session> sessionsOf(Long activityId, LocalDateTime from) {
        return sessions(
                "a.id = :activity AND s.ends_at > :from ORDER BY s.starts_at",
                Map.of("activity", activityId, "from", from));
    }

    List<Session> sessionsBetween(LocalDateTime from, LocalDateTime before) {
        return sessions(
                "s.starts_at >= :from AND s.starts_at < :before ORDER BY s.starts_at, a.kind, a.id",
                Map.of("from", from, "before", before));
    }

    /** Sessions that take bookings, also full ones. */
    List<Session> offered(LocalDateTime after, LocalDateTime before) {
        return sessions(
                "s.open AND a.active AND s.starts_at > :after AND s.starts_at < :before"
                        + " ORDER BY s.starts_at, a.kind, a.id",
                Map.of("after", after, "before", before));
    }

    /** Locks the session, so that its places are counted and taken by one booking at a time. */
    Optional<Session> lockOffered(long sessionId, LocalDateTime after, LocalDateTime before) {
        jdbc.sql("SELECT id FROM activity_session WHERE id = ? FOR UPDATE")
                .param(sessionId)
                .query(Long.class)
                .optional();
        return offered(after, before).stream()
                .filter(session -> session.id() == sessionId)
                .findFirst();
    }

    int peopleOf(long sessionId, Long reservationId) {
        return jdbc.sql("""
                        SELECT COALESCE(SUM(people), 0) FROM activity_booking
                        WHERE session_id = ? AND reservation_id = ? AND status = 'BOOKED'
                        """)
                .params(sessionId, reservationId)
                .query(Integer.class)
                .single();
    }

    boolean exists(String key) {
        return jdbc.sql("SELECT COUNT(*) FROM activity_booking WHERE booking_key = ?")
                        .param(key)
                        .query(Integer.class)
                        .single()
                > 0;
    }

    void book(Session session, Long reservationId, PlacesForm form, Long userId) {
        jdbc.sql("""
                        INSERT INTO activity_booking
                            (session_id, reservation_id, booking_key, people, unit_price, created_by, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(6))
                        """)
                .params(session.id(), reservationId, form.getKey(), form.getPeople(), session.price(), userId)
                .update();
    }

    void cancel(long bookingId) {
        jdbc.sql("UPDATE activity_booking SET status = 'CANCELLED', cancelled_at = UTC_TIMESTAMP(6) WHERE id = ?")
                .param(bookingId)
                .update();
    }

    List<ActivityBooking> bookingsOf(Long reservationId) {
        return bookings("b.reservation_id = :id ORDER BY s.starts_at, b.id", Map.of("id", reservationId));
    }

    List<ActivityBooking> bookedBetween(LocalDateTime from, LocalDateTime before) {
        return bookings(
                "b.status = 'BOOKED' AND s.starts_at >= :from AND s.starts_at < :before ORDER BY s.starts_at, b.id",
                Map.of("from", from, "before", before));
    }

    /** @param condition always a constant from this class */
    private List<Session> sessions(String condition, Map<String, ?> params) {
        return jdbc.sql("""
                        SELECT s.id, s.activity_id, a.name_en, a.name_ar, a.description_en, a.description_ar, a.price,
                               s.starts_at, s.ends_at, s.capacity, s.open,
                               (SELECT COALESCE(SUM(b.people), 0) FROM activity_booking b
                                WHERE b.session_id = s.id AND b.status = 'BOOKED') AS taken
                        FROM activity_session s JOIN activity a ON a.id = s.activity_id
                        WHERE
                        """ + condition)
                .params(params)
                .query((row, index) -> new Session(
                        row.getLong("id"),
                        row.getLong("activity_id"),
                        names(row),
                        details(row),
                        row.getBigDecimal("price"),
                        row.getObject("starts_at", LocalDateTime.class),
                        row.getObject("ends_at", LocalDateTime.class),
                        row.getInt("capacity"),
                        row.getInt("taken"),
                        row.getBoolean("open")))
                .list();
    }

    /** @param condition always a constant from this class */
    private List<ActivityBooking> bookings(String condition, Map<String, ?> params) {
        return jdbc.sql("""
                        SELECT b.id, b.session_id, b.reservation_id, r.booking_number, room.room_number, g.full_name,
                               a.name_en, a.name_ar, s.starts_at, s.ends_at, b.people, b.unit_price, b.status
                        FROM activity_booking b
                        JOIN activity_session s ON s.id = b.session_id
                        JOIN activity a ON a.id = s.activity_id
                        JOIN reservation r ON r.id = b.reservation_id
                        JOIN room ON room.id = r.room_id
                        JOIN guest g ON g.id = r.guest_id
                        WHERE
                        """ + condition)
                .params(params)
                .query((row, index) -> new ActivityBooking(
                        row.getLong("id"),
                        row.getLong("session_id"),
                        row.getLong("reservation_id"),
                        row.getString("booking_number"),
                        row.getString("room_number"),
                        row.getString("full_name"),
                        names(row),
                        row.getObject("starts_at", LocalDateTime.class),
                        row.getObject("ends_at", LocalDateTime.class),
                        row.getInt("people"),
                        row.getBigDecimal("unit_price"),
                        row.getString("status").equals("CANCELLED")))
                .list();
    }

    private static Names names(ResultSet row) throws SQLException {
        return new Names(row.getString("name_en"), row.getString("name_ar"));
    }

    private static Names details(ResultSet row) throws SQLException {
        return new Names(row.getString("description_en"), row.getString("description_ar"));
    }
}
