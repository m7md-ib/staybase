package com.staybase.reservation;

import com.staybase.account.Role;
import com.staybase.account.SignedInUser;
import com.staybase.guest.Guest;
import com.staybase.guest.GuestService;
import com.staybase.hotel.Hotel;
import com.staybase.hotel.HotelRepository;
import com.staybase.room.PriceService;
import com.staybase.room.Room;
import com.staybase.room.RoomRepository;
import com.staybase.room.RoomStatus;
import com.staybase.room.StayPrice;
import com.staybase.room.StayPrice.Night;
import com.staybase.shared.NotFoundException;
import com.staybase.shared.RuleException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Search, book, change and cancel (F9 to F15).
 *
 * <p>Whoever books or changes first locks the room row, so two people wanting the same room are handled one
 * after the other and the second gets a clear answer. If any code ever forgot the lock, the unique key on
 * room and night would still refuse the second booking. READ_COMMITTED lets the second see what the first
 * just saved.
 */
@Service
public class ReservationService {

    private static final int PAGE_SIZE = 50;
    private static final int FURTHEST_YEARS = 2;
    private static final Duration HOLD = Duration.ofMinutes(15);
    /** So one account cannot block the hotel without paying. */
    private static final int MOST_UNPAID_HOLDS = 3;

    /** Without 0, O, 1, I and L, which are easily confused on the phone. */
    private static final String NUMBER_LETTERS = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";

    private static final int NUMBER_LENGTH = 10;

    private final SecureRandom random = new SecureRandom();
    private final ReservationRepository reservations;
    private final NightRepository nights;
    private final ServiceChargeRepository charges;
    private final BookingEmailQueue emails;
    private final RoomRepository rooms;
    private final PriceService prices;
    private final GuestService guests;
    private final HotelRepository hotels;
    private final ApplicationEventPublisher events;

    ReservationService(
            ReservationRepository reservations,
            NightRepository nights,
            ServiceChargeRepository charges,
            BookingEmailQueue emails,
            RoomRepository rooms,
            PriceService prices,
            GuestService guests,
            HotelRepository hotels,
            ApplicationEventPublisher events) {
        this.reservations = reservations;
        this.nights = nights;
        this.charges = charges;
        this.emails = emails;
        this.rooms = rooms;
        this.prices = prices;
        this.guests = guests;
        this.hotels = hotels;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<RoomOffer> search(StayForm stay) {
        return search(stay, 0);
    }

    /** Rooms the booking could move to, its present room included. */
    @Transactional(readOnly = true)
    public List<RoomOffer> searchForChange(String number, SignedInUser user, StayForm stay) {
        return search(stay, find(number, user).getId());
    }

    /** Booked at the desk: confirmed at once and paid before check-out (D10). */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String bookAtDesk(Long guestId, StayForm stay, SignedInUser receptionist) {
        checkStay(stay);
        Guest guest = guests.guest(guestId);
        Room room = lockFreeRoom(stay, 0);
        var reservation = new Reservation(newNumber(), guest, receptionist.getId(), ReservationStatus.CONFIRMED);
        saveStay(reservation, room, stay);
        emails.add(reservation.getId(), BookingEmailQueue.Kind.CONFIRMED);
        return reservation.getBookingNumber();
    }

    /** Booked online: the room is held until it is paid, or the hold ends (D9). */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String bookOnline(StayForm stay, SignedInUser user) {
        checkStay(stay);
        Guest guest = guests.ofUser(user.getId());
        if (reservations.countUnpaidHolds(guest.getId()) >= MOST_UNPAID_HOLDS) {
            throw new RuleException("roomId", "booking.unpaid.many");
        }
        Room room = lockFreeRoom(stay, 0);
        var reservation = new Reservation(newNumber(), guest, user.getId(), ReservationStatus.PENDING_PAYMENT);
        reservation.holdUntil(Instant.now().plus(HOLD));
        saveStay(reservation, room, stay);
        return reservation.getBookingNumber();
    }

    /** All nights get today's prices again (F12). */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void change(String number, SignedInUser user, StayForm stay) {
        Reservation reservation = lock(number, user);
        if (!details(reservation).changeable()) {
            throw new RuleException("checkIn", "booking.change.late");
        }
        checkStay(stay);
        lockInOrder(reservation.getRoom().getId(), stay.getRoomId());
        Room room = lockFreeRoom(stay, reservation.getId());
        nights.delete(reservation.getId());
        saveStay(reservation, room, stay);
        emails.add(reservation.getId(), BookingEmailQueue.Kind.CHANGED);
        events.publishEvent(new AmountDueChanged(reservation));
    }

    /** @return false when it can no longer be cancelled */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean cancel(String number, SignedInUser user) {
        Reservation reservation = lock(number, user);
        if (!details(reservation).cancellable(user.getRole() == Role.RECEPTIONIST)) {
            return false;
        }
        boolean wasConfirmed = reservation.getStatus() == ReservationStatus.CONFIRMED;
        reservation.cancel(Instant.now());
        nights.release(reservation.getId());
        if (wasConfirmed) {
            emails.add(reservation.getId(), BookingEmailQueue.Kind.CANCELLED);
        }
        events.publishEvent(new AmountDueChanged(reservation));
        return true;
    }

    List<Long> endedHolds() {
        return reservations.findUnpaidSince(Instant.now());
    }

    /** Checked again under the lock: the payment may have arrived a moment ago. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    void expireHold(Long id) {
        Reservation reservation = lock(id);
        if (reservation.getStatus() == ReservationStatus.PENDING_PAYMENT
                && !reservation.getHoldExpiresAt().isAfter(Instant.now())) {
            reservation.expire();
            nights.release(id);
        }
    }

    /** For payments: call inside a transaction, before reading what was paid. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Reservation lock(Long id) {
        return reservations.findAndLock(id).orElseThrow(NotFoundException::new);
    }

    /** For payments: as above, only for a booking this user may see. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Reservation lock(String number, SignedInUser user) {
        return visible(reservations.findAndLock(number).orElseThrow(NotFoundException::new), user);
    }

    /** An online booking was paid in full. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void confirmPaid(Reservation reservation) {
        reservation.confirm();
        emails.add(reservation.getId(), BookingEmailQueue.Kind.CONFIRMED);
    }

    /** For arrivals: into the booked room, or another ready one for the booked price. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void checkIn(Reservation reservation, Long roomId) {
        Room room = rooms.findAndLock(roomId).orElseThrow(NotFoundException::new);
        if (room.getStatus() != RoomStatus.AVAILABLE) {
            throw new RuleException("roomId", "checkin.room.busy");
        }
        if (!roomId.equals(reservation.getRoom().getId())) {
            move(reservation, room);
        }
        reservation.checkIn(Instant.now());
        room.setStatus(RoomStatus.OCCUPIED);
    }

    /** For departures. Nights not used are free again, but stay on the bill. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void checkOut(Reservation reservation) {
        Room room = rooms.findAndLock(reservation.getRoom().getId()).orElseThrow(NotFoundException::new);
        reservation.checkOut(Instant.now());
        nights.releaseFrom(reservation.getId(), hotels.get().today());
        room.setStatus(RoomStatus.NEEDS_CLEANING);
    }

    /** The guest never came: the room is free again and nothing is refunded (D11). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void markNoShow(Reservation reservation) {
        reservation.markNoShow();
        nights.release(reservation.getId());
    }

    /** Confirmed bookings whose guest should be here by this day. */
    @Transactional(readOnly = true)
    public List<Reservation> expectedUntil(LocalDate day) {
        return reservations.findExpected(day);
    }

    /** Guests in the hotel now. */
    @Transactional(readOnly = true)
    public List<Reservation> staying() {
        return reservations.findStaying();
    }

    @Transactional(readOnly = true)
    public BookingDetails details(String number, SignedInUser user) {
        return details(find(number, user));
    }

    /** For background jobs, where nobody is logged in. */
    @Transactional(readOnly = true)
    BookingDetails details(String number) {
        return details(reservations.findByNumber(number).orElseThrow(NotFoundException::new));
    }

    @Transactional(readOnly = true)
    public List<Reservation> ofGuest(SignedInUser guest) {
        return reservations.findOfUser(guest.getId());
    }

    /** For reception: every booking of a guest record, the newest stay first. */
    @Transactional(readOnly = true)
    public List<Reservation> ofGuest(Long guestId) {
        return reservations.findOfGuest(guestId);
    }

    /** @param text part of the guest's name, or a whole booking number */
    @Transactional(readOnly = true)
    public Slice<Reservation> all(ReservationStatus status, LocalDate from, LocalDate to, String text, int page) {
        return reservations.search(
                status, from, to, text == null ? "" : text.strip(), PageRequest.of(Math.max(page, 0), PAGE_SIZE));
    }

    private List<RoomOffer> search(StayForm stay, long exceptReservationId) {
        checkStay(stay);
        List<Room> free = rooms.findFree(stay.getCheckIn(), stay.getCheckOut(), stay.getGuests(), exceptReservationId);
        Map<Long, StayPrice> priceByRoom = prices.pricesOf(free, stay.getCheckIn(), stay.getCheckOut());
        return free.stream()
                .map(room -> new RoomOffer(room, priceByRoom.get(room.getId()), 1))
                .toList();
    }

    private void checkStay(StayForm stay) {
        PriceService.checkDates(stay.getCheckIn(), stay.getCheckOut());
        LocalDate today = hotels.get().today();
        if (stay.getCheckIn().isBefore(today)) {
            throw new RuleException("checkIn", "stay.past");
        }
        if (stay.getCheckIn().isAfter(today.plusYears(FURTHEST_YEARS))) {
            throw new RuleException("checkIn", "stay.far");
        }
    }

    /** Always the lower id first, so two changes that swap rooms cannot wait for each other forever. */
    private void lockInOrder(Long oldRoomId, Long newRoomId) {
        Stream.of(oldRoomId, newRoomId == null ? oldRoomId : newRoomId)
                .distinct()
                .sorted()
                .forEach(rooms::findAndLock);
    }

    private Room lockFreeRoom(StayForm stay, long exceptReservationId) {
        if (stay.getRoomId() == null) {
            throw new RuleException("roomId", "stay.choose");
        }
        Room room = rooms.findAndLock(stay.getRoomId()).orElseThrow(NotFoundException::new);
        if (room.getCapacity() < stay.getGuests()) {
            throw new RuleException("roomId", "stay.capacity");
        }
        if (room.getStatus() == RoomStatus.OUT_OF_SERVICE
                || rooms.countTakenNights(room.getId(), stay.getCheckIn(), stay.getCheckOut(), exceptReservationId)
                        > 0) {
            throw new RuleException("roomId", "stay.taken");
        }
        return room;
    }

    private void saveStay(Reservation reservation, Room room, StayForm stay) {
        Hotel hotel = hotels.get();
        StayPrice price = prices.priceOf(room.getId(), stay.getCheckIn(), stay.getCheckOut());
        reservation.setStay(room, stay.getCheckIn(), stay.getCheckOut(), stay.getGuests(), hotel.taxRate());
        saveNights(reservation, room, price.nights());
    }

    private void move(Reservation reservation, Room room) {
        LocalDate checkIn = reservation.getCheckInDate();
        LocalDate checkOut = reservation.getCheckOutDate();
        if (room.getCapacity() < reservation.getGuestCount()) {
            throw new RuleException("roomId", "stay.capacity");
        }
        if (rooms.countTakenNights(room.getId(), checkIn, checkOut, reservation.getId()) > 0) {
            throw new RuleException("roomId", "stay.taken");
        }
        List<Night> booked = nights.of(reservation.getId());
        nights.delete(reservation.getId());
        reservation.moveTo(room);
        saveNights(reservation, room, booked);
    }

    private void saveNights(Reservation reservation, Room room, List<Night> booked) {
        reservations.saveAndFlush(reservation);
        try {
            nights.add(reservation.getId(), room.getId(), booked);
        } catch (DuplicateKeyException roomTaken) {
            throw new RuleException("roomId", "stay.taken");
        }
    }

    private Reservation find(String number, SignedInUser user) {
        return visible(reservations.findByNumber(number).orElseThrow(NotFoundException::new), user);
    }

    /** Another guest's booking looks exactly like one that does not exist (F15). */
    private static Reservation visible(Reservation reservation, SignedInUser user) {
        boolean own = user.getId().equals(reservation.getGuest().getUserId());
        if (user.getRole() == Role.GUEST && !own) {
            throw new NotFoundException();
        }
        return reservation;
    }

    /** Call inside a transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public BookingDetails details(Reservation reservation) {
        Hotel hotel = hotels.get();
        StayPrice price = StayPrice.of(nights.of(reservation.getId()), reservation.getTaxRate(), hotel.moneyDigits());
        ServiceBill services =
                ServiceBill.of(charges.of(reservation.getId()), reservation.getTaxRate(), hotel.moneyDigits());
        return new BookingDetails(reservation, price, services, hotel.changeDeadline(reservation.getCheckInDate()));
    }

    @Transactional(readOnly = true)
    public DailyExpenses expenses(BookingDetails booking) {
        Hotel hotel = hotels.get();
        return DailyExpenses.of(
                booking, charges.daily(booking.reservation().getId(), hotel.timeZone()), hotel.moneyDigits());
    }

    private String newNumber() {
        return random.ints(NUMBER_LENGTH, 0, NUMBER_LETTERS.length())
                .mapToObj(index -> NUMBER_LETTERS.substring(index, index + 1))
                .reduce("", String::concat);
    }
}
