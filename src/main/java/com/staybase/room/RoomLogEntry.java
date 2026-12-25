package com.staybase.room;

import java.time.Instant;

/** {@code note} may be null. */
public record RoomLogEntry(Kind kind, String note, String recordedBy, Instant recordedAt) {

    public enum Kind {
        CLEANED,
        REPAIRED,
        /** Only written when the status of the room changes. */
        OUT_OF_SERVICE,
        RETURNED
    }
}
