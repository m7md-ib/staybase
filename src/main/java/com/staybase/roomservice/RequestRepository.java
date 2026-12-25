package com.staybase.roomservice;

import com.staybase.guest.Diet;
import com.staybase.guest.GuestCare;
import com.staybase.guest.PersonalDataCipher;
import com.staybase.roomservice.ServiceRequest.Line;
import com.staybase.shared.Names;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Orders and the notifications about them. */
@Repository
class RequestRepository {

    private static final int LATEST = 50;
    private static final String OPEN = "q.status IN ('RECEIVED', 'IN_PROGRESS')";

    /** An order as it is now, for the change about to be made. */
    record State(long reservationId, RequestStatus status) {}

    private final JdbcClient jdbc;
    private final PersonalDataCipher cipher;

    RequestRepository(JdbcClient jdbc, PersonalDataCipher cipher) {
        this.cipher = cipher;
        this.jdbc = jdbc;
    }

    boolean exists(String key) {
        return jdbc.sql("SELECT COUNT(*) FROM service_request WHERE request_key = ?")
                        .param(key)
                        .query(Integer.class)
                        .single()
                > 0;
    }

    void add(Long reservationId, OrderForm form, Map<ServiceItem, Integer> ordered) {
        jdbc.sql("""
                        INSERT INTO service_request (reservation_id, request_key, note, created_at)
                        VALUES (?, ?, ?, UTC_TIMESTAMP(6))
                        """).params(reservationId, form.getKey(), form.getNote()).update();
        ordered.forEach((item, quantity) -> jdbc.sql("""
                        INSERT INTO service_request_item (service_request_id, service_item_id, quantity, unit_price)
                        SELECT id, ?, ?, ? FROM service_request WHERE request_key = ?
                        """)
                .params(item.id(), quantity, item.price(), form.getKey())
                .update());
    }

    Optional<State> state(long id) {
        return jdbc.sql("SELECT reservation_id, status FROM service_request WHERE id = ?")
                .param(id)
                .query((row, index) ->
                        new State(row.getLong("reservation_id"), RequestStatus.valueOf(row.getString("status"))))
                .optional();
    }

    void setStatus(long id, RequestStatus status, Long userId) {
        jdbc.sql("UPDATE service_request SET status = ?, handled_by_user_id = ? WHERE id = ?")
                .params(status.name(), userId, id)
                .update();
    }

    List<ServiceRequest> open() {
        return find(OPEN + " ORDER BY q.created_at, q.id", Map.of());
    }

    List<ServiceRequest> latestClosed() {
        return find("NOT " + OPEN + " ORDER BY q.updated_at DESC, q.id DESC LIMIT " + LATEST, Map.of());
    }

    List<ServiceRequest> ofReservation(Long reservationId) {
        return find(
                "q.reservation_id = :reservation ORDER BY q.created_at DESC, q.id DESC",
                Map.of("reservation", reservationId));
    }

    int countOpen(Long reservationId) {
        return jdbc.sql("SELECT COUNT(*) FROM service_request q WHERE q.reservation_id = ? AND " + OPEN)
                .param(reservationId)
                .query(Integer.class)
                .single();
    }

    int countReceived() {
        return jdbc.sql("SELECT COUNT(*) FROM service_request WHERE status = 'RECEIVED'")
                .query(Integer.class)
                .single();
    }

    void notify(Long userId, long requestId, RequestStatus status) {
        jdbc.sql("""
                        INSERT INTO notification (user_id, service_request_id, request_status, created_at)
                        VALUES (?, ?, ?, UTC_TIMESTAMP(6))
                        """).params(userId, requestId, status.name()).update();
    }

    int countUnread(Long userId) {
        return jdbc.sql("SELECT COUNT(*) FROM notification WHERE user_id = ? AND read_at IS NULL")
                .param(userId)
                .query(Integer.class)
                .single();
    }

    List<Notification> notifications(Long userId, Locale locale) {
        return jdbc.sql("""
                        SELECT n.id, r.booking_number, n.request_status, n.created_at, n.read_at,
                               (SELECT GROUP_CONCAT(IF(:english, i.name_en, i.name_ar) ORDER BY i.id SEPARATOR ' · ')
                                FROM service_request_item l JOIN service_item i ON i.id = l.service_item_id
                                WHERE l.service_request_id = q.id) AS items
                        FROM notification n
                        JOIN service_request q ON q.id = n.service_request_id
                        JOIN reservation r ON r.id = q.reservation_id
                        WHERE n.user_id = :user
                        ORDER BY n.id DESC LIMIT :latest
                        """)
                .param("english", locale.getLanguage().equals("en"))
                .param("user", userId)
                .param("latest", LATEST)
                .query((row, index) -> new Notification(
                        row.getLong("id"),
                        row.getString("booking_number"),
                        RequestStatus.valueOf(row.getString("request_status")),
                        row.getString("items"),
                        time(row, "created_at"),
                        row.getObject("read_at") == null))
                .list();
    }

    void markRead(Long userId, long lastId) {
        jdbc.sql("""
                        UPDATE notification SET read_at = UTC_TIMESTAMP(6)
                        WHERE user_id = ? AND read_at IS NULL AND id <= ?
                        """).params(userId, lastId).update();
    }

    /** @param condition always a constant from this class */
    private List<ServiceRequest> find(String condition, Map<String, ?> params) {
        List<ServiceRequest> found = jdbc.sql("""
                        SELECT q.id, r.booking_number, room.room_number, g.full_name, q.status, q.note, q.created_at,
                               g.diet, g.allergies_cipher
                        FROM service_request q
                        JOIN reservation r ON r.id = q.reservation_id
                        JOIN room ON room.id = r.room_id
                        JOIN guest g ON g.id = r.guest_id
                        WHERE
                        """ + condition)
                .params(params)
                .query((row, index) -> new ServiceRequest(
                        row.getLong("id"),
                        row.getString("booking_number"),
                        row.getString("room_number"),
                        row.getString("full_name"),
                        RequestStatus.valueOf(row.getString("status")),
                        row.getString("note"),
                        time(row, "created_at"),
                        care(row),
                        new ArrayList<>()))
                .list();
        addLines(found);
        return found;
    }

    private void addLines(List<ServiceRequest> requests) {
        if (requests.isEmpty()) {
            return;
        }
        Map<Long, ServiceRequest> byId = requests.stream()
                .collect(Collectors.toMap(ServiceRequest::id, request -> request, (a, b) -> a, HashMap::new));
        jdbc.sql("""
                        SELECT l.service_request_id, i.category, i.name_en, i.name_ar, l.quantity
                        FROM service_request_item l JOIN service_item i ON i.id = l.service_item_id
                        WHERE l.service_request_id IN (:ids) ORDER BY i.category, i.id
                        """).param("ids", byId.keySet()).query(row -> {
            byId.get(row.getLong("service_request_id"))
                    .lines()
                    .add(new Line(
                            ServiceItem.Category.valueOf(row.getString("category")),
                            new Names(row.getString("name_en"), row.getString("name_ar")),
                            row.getInt("quantity")));
        });
    }

    private GuestCare care(ResultSet row) throws SQLException {
        String diet = row.getString("diet");
        byte[] allergies = row.getBytes("allergies_cipher");
        return new GuestCare(
                diet == null ? null : Diet.valueOf(diet), allergies == null ? null : cipher.decrypt(allergies), null);
    }

    private static Instant time(ResultSet row, String column) throws SQLException {
        return row.getObject(column, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
