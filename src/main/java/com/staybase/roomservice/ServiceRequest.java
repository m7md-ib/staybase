package com.staybase.roomservice;

import com.staybase.guest.GuestCare;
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
        GuestCare care,
        List<Line> lines) {

    /** Diet and allergies matter to reception only when something to eat was ordered. */
    public boolean food() {
        return lines.stream().anyMatch(line -> line.category() == ServiceItem.Category.FOOD);
    }

    public record Line(ServiceItem.Category category, Names names, int quantity) {}
}
