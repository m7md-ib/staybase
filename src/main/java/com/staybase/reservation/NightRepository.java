package com.staybase.reservation;

import com.staybase.room.StayPrice.Night;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The booked nights. The unique key on room and night makes double booking impossible (ADR 0002). */
@Repository
class NightRepository {

    private final JdbcClient jdbc;

    NightRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Fails with DuplicateKeyException when another booking holds one of the nights. */
    void add(Long reservationId, Long roomId, List<Night> nights) {
        for (Night night : nights) {
            jdbc.sql("INSERT INTO reservation_night (reservation_id, stay_date, room_id, price) VALUES (?, ?, ?, ?)")
                    .params(reservationId, night.date(), roomId, night.price())
                    .update();
        }
    }

    void delete(Long reservationId) {
        jdbc.sql("DELETE FROM reservation_night WHERE reservation_id = ?")
                .param(reservationId)
                .update();
    }

    /** Frees the room but keeps the nights and prices as history. */
    void release(Long reservationId) {
        jdbc.sql("UPDATE reservation_night SET blocks_room = NULL WHERE reservation_id = ?")
                .param(reservationId)
                .update();
    }

    /** Frees the nights a guest who leaves early will not use. */
    void releaseFrom(Long reservationId, LocalDate firstFree) {
        jdbc.sql("UPDATE reservation_night SET blocks_room = NULL WHERE reservation_id = ? AND stay_date >= ?")
                .params(reservationId, firstFree)
                .update();
    }

    List<Night> of(Long reservationId) {
        return jdbc.sql("SELECT stay_date, price FROM reservation_night WHERE reservation_id = ? ORDER BY stay_date")
                .param(reservationId)
                .query((row, index) ->
                        new Night(row.getObject("stay_date", LocalDate.class), null, row.getBigDecimal("price")))
                .list();
    }
}
