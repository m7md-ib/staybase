package com.staybase.stay;

import com.staybase.reservation.Reservation;
import com.staybase.room.Room;

/**
 * One room on the board.
 *
 * @param booking of the guest who is in the room, or who arrives today; null for neither
 */
public record RoomCard(Room room, State state, Reservation booking) {

    /** The status of the room, plus "reserved": ready, and its guest arrives today. */
    public enum State {
        AVAILABLE,
        RESERVED,
        OCCUPIED,
        NEEDS_CLEANING,
        OUT_OF_SERVICE
    }

    static RoomCard of(Room room, Reservation staying, Reservation arriving) {
        State state = switch (room.getStatus()) {
            case AVAILABLE -> arriving == null ? State.AVAILABLE : State.RESERVED;
            case OCCUPIED -> State.OCCUPIED;
            case NEEDS_CLEANING -> State.NEEDS_CLEANING;
            case OUT_OF_SERVICE -> State.OUT_OF_SERVICE;
        };
        return new RoomCard(room, state, staying != null ? staying : arriving);
    }
}
