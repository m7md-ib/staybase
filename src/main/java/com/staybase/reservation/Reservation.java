package com.staybase.reservation;

import com.staybase.guest.Guest;
import com.staybase.room.Room;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** One booking of one room. Its nights and their prices are rows of reservation_night. */
@Entity
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String bookingNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    private Guest guest;

    @ManyToOne(fetch = FetchType.LAZY)
    private Room room;

    private Long createdByUserId;
    private LocalDate checkInDate;
    private LocalDate checkOutDate;
    private int guestCount;

    @Enumerated(EnumType.STRING)
    private ReservationStatus status;

    private BigDecimal taxRate;
    private Instant holdExpiresAt;
    private Instant checkedInAt;
    private Instant checkedOutAt;
    private Instant cancelledAt;

    @Version
    private int version;

    protected Reservation() {}

    Reservation(String bookingNumber, Guest guest, Long createdByUserId, ReservationStatus status) {
        this.bookingNumber = bookingNumber;
        this.guest = guest;
        this.createdByUserId = createdByUserId;
        this.status = status;
    }

    void setStay(Room newRoom, LocalDate checkIn, LocalDate checkOut, int guests, BigDecimal newTaxRate) {
        room = newRoom;
        checkInDate = checkIn;
        checkOutDate = checkOut;
        guestCount = guests;
        taxRate = newTaxRate;
    }

    /** Keeps the room for an online booking until it is paid. */
    void holdUntil(Instant end) {
        holdExpiresAt = end;
    }

    void confirm() {
        status = ReservationStatus.CONFIRMED;
        holdExpiresAt = null;
    }

    void expire() {
        status = ReservationStatus.EXPIRED;
    }

    void cancel(Instant when) {
        status = ReservationStatus.CANCELLED;
        cancelledAt = when;
    }

    /** To another room for the same nights and prices. */
    void moveTo(Room newRoom) {
        room = newRoom;
    }

    void checkIn(Instant when) {
        status = ReservationStatus.CHECKED_IN;
        checkedInAt = when;
    }

    void checkOut(Instant when) {
        status = ReservationStatus.CHECKED_OUT;
        checkedOutAt = when;
    }

    void markNoShow() {
        status = ReservationStatus.NO_SHOW;
    }

    public Long getId() {
        return id;
    }

    public String getBookingNumber() {
        return bookingNumber;
    }

    public Guest getGuest() {
        return guest;
    }

    public Room getRoom() {
        return room;
    }

    public LocalDate getCheckInDate() {
        return checkInDate;
    }

    public LocalDate getCheckOutDate() {
        return checkOutDate;
    }

    public int getGuestCount() {
        return guestCount;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public Instant getHoldExpiresAt() {
        return holdExpiresAt;
    }

    public Instant getCheckedInAt() {
        return checkedInAt;
    }

    public Instant getCheckedOutAt() {
        return checkedOutAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public BigDecimal getTaxRate() {
        return taxRate;
    }
}
