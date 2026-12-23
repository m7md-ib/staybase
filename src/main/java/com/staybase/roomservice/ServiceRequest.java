package com.staybase.roomservice;

import com.staybase.shared.Names;
import java.time.Instant;
import java.util.List;

/** One order from a room (F21). */
public record ServiceRequest(
        long id,
        String bookingNumber,
        String roomNumber,
        String guestName,
        RequestStatus status,
        String note,
        Instant createdAt,
        List<Line> lines) {

    public record Line(Names names, int quantity) {}
}
