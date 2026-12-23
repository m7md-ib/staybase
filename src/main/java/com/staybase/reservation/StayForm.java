package com.staybase.reservation;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/** Dates, number of guests and, once chosen, the room. Used to search, book and change. */
public class StayForm {

    @NotNull(message = "{form.required}")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate checkIn;

    @NotNull(message = "{form.required}")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate checkOut;

    @NotNull(message = "{form.required}")
    @Min(value = 1, message = "{room.capacity.range}")
    @Max(value = 20, message = "{room.capacity.range}")
    private Integer guests = 1;

    private Long roomId;

    static StayForm of(Reservation reservation) {
        var form = new StayForm();
        form.checkIn = reservation.getCheckInDate();
        form.checkOut = reservation.getCheckOutDate();
        form.guests = reservation.getGuestCount();
        return form;
    }

    public LocalDate getCheckIn() {
        return checkIn;
    }

    public void setCheckIn(LocalDate checkIn) {
        this.checkIn = checkIn;
    }

    public LocalDate getCheckOut() {
        return checkOut;
    }

    public void setCheckOut(LocalDate checkOut) {
        this.checkOut = checkOut;
    }

    public Integer getGuests() {
        return guests;
    }

    public void setGuests(Integer guests) {
        this.guests = guests;
    }

    public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
    }
}
