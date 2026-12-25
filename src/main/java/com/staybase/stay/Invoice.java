package com.staybase.stay;

import com.staybase.reservation.BookingDetails;
import com.staybase.reservation.Reservation;
import com.staybase.reservation.ServiceBill;
import com.staybase.room.StayPrice.Night;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The bill of a stay (F18). Once issued it is stored as it is, so later price changes never alter it.
 *
 * @param issuedAt null while the guest is still in the hotel
 */
public record Invoice(
        String number, Instant issuedAt, List<Line> lines, BigDecimal subtotal, BigDecimal tax, BigDecimal total) {

    public enum Kind {
        ROOM,
        SERVICE,
        ACTIVITY
    }

    /** @param description the same for readers of both languages: room number and nights, or both names of a service */
    public record Line(Kind kind, String description, int quantity, BigDecimal unitPrice) {

        public BigDecimal total() {
            return unitPrice.multiply(BigDecimal.valueOf(quantity));
        }
    }

    static Invoice draft(BookingDetails booking) {
        Reservation reservation = booking.reservation();
        ServiceBill services = booking.services();
        var lines =
                roomLines(reservation.getRoom().getRoomNumber(), booking.price().nights());
        services.charges()
                .forEach(charge -> lines.add(new Line(
                        charge.kind() == ServiceBill.Kind.ACTIVITY ? Kind.ACTIVITY : Kind.SERVICE,
                        charge.names().en() + " / " + charge.names().ar(),
                        charge.quantity(),
                        charge.unitPrice())));
        return new Invoice(
                "INV-" + reservation.getBookingNumber(),
                null,
                lines,
                booking.price().subtotal().add(services.subtotal()),
                booking.price().tax().add(services.tax()),
                booking.price().total().add(services.total()));
    }

    /** One line for each run of nights with the same price. */
    static List<Line> roomLines(String roomNumber, List<Night> nights) {
        var lines = new ArrayList<Line>();
        int first = 0;
        for (int next = 1; next <= nights.size(); next++) {
            BigDecimal price = nights.get(first).price();
            if (next == nights.size() || nights.get(next).price().compareTo(price) != 0) {
                LocalDate from = nights.get(first).date();
                LocalDate to = nights.get(next - 1).date();
                String dates = from.equals(to) ? from.toString() : from + " – " + to;
                lines.add(new Line(Kind.ROOM, roomNumber + ", " + dates, next - first, price));
                first = next;
            }
        }
        return lines;
    }
}
