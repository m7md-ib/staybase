package com.staybase.room;

import com.staybase.room.RoomLogEntry.Kind;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Entries are only ever added and read, never changed. */
@Repository
class RoomLogRepository {

    private static final int LATEST = 50;

    private final JdbcClient jdbc;

    RoomLogRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void add(Long roomId, Kind kind, String note, Long userId) {
        jdbc.sql("""
                        INSERT INTO room_log (room_id, kind, note, recorded_by, recorded_at)
                        VALUES (?, ?, ?, ?, UTC_TIMESTAMP(6))
                        """).params(roomId, kind.name(), note, userId).update();
    }

    List<RoomLogEntry> latest(Long roomId) {
        return jdbc.sql("""
                        SELECT l.kind, l.note, l.recorded_at,
                               COALESCE(CONCAT(e.first_name, ' ', e.last_name), u.email) AS recorded_by
                        FROM room_log l
                        JOIN app_user u ON u.id = l.recorded_by
                        LEFT JOIN employee e ON e.user_id = u.id
                        WHERE l.room_id = ? ORDER BY l.id DESC LIMIT ?
                        """)
                .params(roomId, LATEST)
                .query((row, index) -> new RoomLogEntry(
                        Kind.valueOf(row.getString("kind")),
                        row.getString("note"),
                        row.getString("recorded_by"),
                        row.getObject("recorded_at", LocalDateTime.class).toInstant(ZoneOffset.UTC)))
                .list();
    }
}
