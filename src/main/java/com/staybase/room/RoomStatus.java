package com.staybase.room;

/** What the room is like right now. Future availability comes from reservations (D13). */
public enum RoomStatus {
    AVAILABLE,
    OCCUPIED,
    NEEDS_CLEANING,
    OUT_OF_SERVICE
}
