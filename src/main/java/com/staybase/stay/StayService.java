package com.staybase.stay;

import com.staybase.account.SignedInUser;
import com.staybase.activity.ActivityService;
import com.staybase.guest.GuestService;
import com.staybase.payment.PaymentService;
import com.staybase.reservation.BookingDetails;
import com.staybase.reservation.Reservation;
import com.staybase.reservation.ReservationService;
import com.staybase.reservation.ReservationStatus;
import com.staybase.room.Room;
import com.staybase.room.RoomRepository;
import com.staybase.room.RoomStatus;
import com.staybase.roomservice.RequestService;
import com.staybase.shared.NotFoundException;
import com.staybase.shared.RuleException;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Arrival, departure and the invoice (F16 to F18).
 *
 * <p>Each step locks the booking first and then the room, in the same order as changes and payments. So a
 * repeated click, a payment and a check-out of the same booking are handled one after the other.
 */
@Service
public class StayService {

    private final ReservationService reservations;
    private final PaymentService payments;
    private final GuestService guests;
    private final RequestService requests;
    private final ActivityService activities;
    private final RoomRepository rooms;
    private final InvoiceRepository invoices;

    StayService(
            ReservationService reservations,
            PaymentService payments,
            GuestService guests,
            RequestService requests,
            ActivityService activities,
            RoomRepository rooms,
            InvoiceRepository invoices) {
        this.reservations = reservations;
        this.payments = payments;
        this.guests = guests;
        this.requests = requests;
        this.activities = activities;
        this.rooms = rooms;
        this.invoices = invoices;
    }

    /** Rooms the guest can enter now and keep for all booked nights: the booked room first, then its type. */
    @Transactional(readOnly = true)
    public List<Room> readyRooms(Reservation booking) {
        Room booked = booking.getRoom();
        return rooms
                .findFree(booking.getCheckInDate(), booking.getCheckOutDate(), booking.getGuestCount(), booking.getId())
                .stream()
                .filter(room -> room.getStatus() == RoomStatus.AVAILABLE)
                .sorted(Comparator.comparing((Room room) -> !room.getId().equals(booked.getId()))
                        .thenComparing(room -> !room.getRoomType()
                                .getId()
                                .equals(booked.getRoomType().getId())))
                .toList();
    }

    /** Needs an ID on record (D4) and a room that is ready. Repeating it changes nothing. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void checkIn(String number, CheckInForm form, SignedInUser receptionist) {
        Reservation reservation = reservations.lock(number, receptionist);
        if (reservation.getStatus() == ReservationStatus.CHECKED_IN) {
            return;
        }
        if (!reservations.details(reservation).arrivalOpen()) {
            throw new RuleException("roomId", "checkin.closed");
        }
        guests.requireId(reservation.getGuest().getId(), form.getIdType(), form.getIdNumber());
        reservations.checkIn(reservation, form.getRoomId());
    }

    /** @return false when it is too early to say, or the booking is not waiting for its guest */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean markNoShow(String number, SignedInUser receptionist) {
        Reservation reservation = reservations.lock(number, receptionist);
        if (!reservations.details(reservation).absent()) {
            return false;
        }
        reservations.markNoShow(reservation);
        return true;
    }

    /** @return false when the guest is not in the hotel or still has to pay (D7), or an order is open (D17)
     *     or an activity is still to come (D21) */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean checkOut(String number, SignedInUser receptionist) {
        Reservation reservation = reservations.lock(number, receptionist);
        if (reservation.getStatus() == ReservationStatus.CHECKED_OUT) {
            return true;
        }
        if (reservation.getStatus() != ReservationStatus.CHECKED_IN
                || payments.ledger(number, receptionist).balance().signum() > 0
                || requests.countOpen(reservation) > 0
                || activities.countUpcoming(reservation) > 0) {
            return false;
        }
        reservations.checkOut(reservation);
        invoices.add(reservation.getId(), Invoice.draft(reservations.details(reservation)));
        return true;
    }

    /** What the invoice would say now. */
    public Invoice draft(BookingDetails booking) {
        return Invoice.draft(booking);
    }

    @Transactional(readOnly = true)
    public Invoice invoice(BookingDetails booking) {
        return invoices.find(booking.reservation().getId()).orElseThrow(NotFoundException::new);
    }
}
