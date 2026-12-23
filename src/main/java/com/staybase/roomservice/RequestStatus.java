package com.staybase.roomservice;

/** In the order an order goes through them. */
public enum RequestStatus {
    RECEIVED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED;

    public boolean open() {
        return this == RECEIVED || this == IN_PROGRESS;
    }

    /** Only forward; a finished or cancelled order stays as it is. */
    boolean canBecome(RequestStatus next) {
        return open() && next.ordinal() > ordinal();
    }
}
