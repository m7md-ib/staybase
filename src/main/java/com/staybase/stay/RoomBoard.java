package com.staybase.stay;

import static java.util.stream.Collectors.toMap;

import com.staybase.reservation.Reservation;
import com.staybase.reservation.ReservationService;
import com.staybase.room.Room;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Joins rooms with the guests who are in them or arrive today. */
@Component
class RoomBoard {

    private final ReservationService reservations;

    RoomBoard(ReservationService reservations) {
        this.reservations = reservations;
    }

    List<RoomCard> cards(Collection<Room> rooms, LocalDate today) {
        return cards(rooms, reservations.staying(), reservations.expectedUntil(today), today);
    }

    /** @param expected may hold late guests; one whose booked nights are all over does not reserve the room */
    static List<RoomCard> cards(
            Collection<Room> rooms, List<Reservation> staying, List<Reservation> expected, LocalDate today) {
        Map<Long, Reservation> inRoom = byRoom(staying);
        Map<Long, Reservation> arriving = byRoom(expected.stream()
                .filter(booking -> booking.getCheckOutDate().isAfter(today))
                .toList());
        return rooms.stream()
                .map(room -> RoomCard.of(room, inRoom.get(room.getId()), arriving.get(room.getId())))
                .toList();
    }

    private static Map<Long, Reservation> byRoom(List<Reservation> bookings) {
        return bookings.stream().collect(toMap(booking -> booking.getRoom().getId(), booking -> booking));
    }
}
