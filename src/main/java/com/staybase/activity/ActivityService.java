package com.staybase.activity;

import com.staybase.account.Role;
import com.staybase.account.SignedInUser;
import com.staybase.hotel.Hotel;
import com.staybase.hotel.HotelRepository;
import com.staybase.reservation.AmountDueChanged;
import com.staybase.reservation.Reservation;
import com.staybase.reservation.ReservationService;
import com.staybase.reservation.ReservationStatus;
import com.staybase.shared.NotFoundException;
import com.staybase.shared.RuleException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gym, pool, spa and tours.
 *
 * <p>Places are part of the bill, so booking and cancelling them locks the stay first, like orders and check-out,
 * and then the session. Two guests can therefore never take the same last place.
 */
@Service
public class ActivityService {

    static final int MOST_DAYS = 31;

    private final ActivityRepository activities;
    private final ReservationService reservations;
    private final HotelRepository hotels;
    private final ApplicationEventPublisher events;

    ActivityService(
            ActivityRepository activities,
            ReservationService reservations,
            HotelRepository hotels,
            ApplicationEventPublisher events) {
        this.activities = activities;
        this.reservations = reservations;
        this.hotels = hotels;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<Activity> all() {
        return activities.all();
    }

    @Transactional(readOnly = true)
    public Activity activity(Long id) {
        return activities.all().stream()
                .filter(activity -> activity.id().equals(id))
                .findFirst()
                .orElseThrow(NotFoundException::new);
    }

    /** @param id null to add an activity. A new price is for new bookings only. */
    @Transactional
    public void save(Long id, ActivityForm form) {
        if (form.getPrice().stripTrailingZeros().scale() > hotels.get().moneyDigits()) {
            throw new RuleException("price", "room.price.digits");
        }
        if (id == null) {
            activities.add(form);
        } else {
            activities.update(activity(id).id(), form);
        }
    }

    @Transactional
    public void setActive(Long id, boolean active) {
        activities.setActive(activity(id).id(), active);
    }

    /** All days or none. */
    @Transactional
    public void addSessions(Long activityId, SessionForm form) {
        LocalDate first = form.getFirstDay();
        LocalDate last = form.getLastDay();
        activity(activityId);
        if (!form.getEnd().isAfter(form.getStart())) {
            throw new RuleException("end", "activity.end.order");
        }
        if (!first.atTime(form.getStart()).isAfter(now())) {
            throw new RuleException("firstDay", "activity.past");
        }
        if (last.isBefore(first) || !last.isBefore(first.plusDays(MOST_DAYS))) {
            throw new RuleException("lastDay", "activity.days.range");
        }
        try {
            first.datesUntil(last.plusDays(1))
                    .forEach(day -> activities.addSession(
                            activityId, day.atTime(form.getStart()), day.atTime(form.getEnd()), form.getCapacity()));
        } catch (DuplicateKeyException sameStart) {
            throw new RuleException("start", "activity.start.taken");
        }
    }

    /** A closed session keeps its bookings and takes no new ones. */
    @Transactional
    public void setOpen(Long activityId, long sessionId, boolean open) {
        if (!activities.setOpen(activityId, sessionId, open)) {
            throw new NotFoundException();
        }
    }

    @Transactional(readOnly = true)
    public List<Session> upcoming(Long activityId) {
        return activities.sessionsOf(activityId, now());
    }

    @Transactional(readOnly = true)
    public List<Session> on(LocalDate day) {
        return activities.sessionsBetween(day.atStartOfDay(), day.plusDays(1).atStartOfDay());
    }

    @Transactional(readOnly = true)
    public List<ActivityBooking> bookedOn(LocalDate day) {
        return activities.bookedBetween(day.atStartOfDay(), day.plusDays(1).atStartOfDay());
    }

    /** What a guest can still take part in before leaving. */
    @Transactional(readOnly = true)
    public List<Session> offeredTo(Reservation stay) {
        return activities.offered(now(), leaving(stay));
    }

    @Transactional(readOnly = true)
    public List<ActivityBooking> of(Reservation stay) {
        return activities.bookingsOf(stay.getId());
    }

    /** By the guest, or by reception for a guest who asks. Sending the same form twice books once. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void book(String number, PlacesForm form, SignedInUser user) {
        Reservation stay = reservations.lock(number, user);
        if (activities.exists(form.getKey())) {
            return;
        }
        if (stay.getStatus() != ReservationStatus.CHECKED_IN) {
            throw new RuleException("sessionId", "activity.closed");
        }
        Session session = activities
                .lockOffered(form.getSessionId(), now(), leaving(stay))
                .orElseThrow(() -> new RuleException("sessionId", "activity.gone"));
        if (activities.peopleOf(session.id(), stay.getId()) + form.getPeople() > stay.getGuestCount()) {
            throw new RuleException("people", "activity.people.stay");
        }
        if (form.getPeople() > session.left()) {
            throw new RuleException("people", "activity.full");
        }
        activities.book(session, stay.getId(), form, user.getId());
    }

    /** @return false when it is too late; repeating it changes nothing */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean cancel(String number, long bookingId, SignedInUser user) {
        Reservation stay = reservations.lock(number, user);
        ActivityBooking booking = activities.bookingsOf(stay.getId()).stream()
                .filter(found -> found.id() == bookingId)
                .findFirst()
                .orElseThrow(NotFoundException::new);
        if (booking.cancelled()) {
            return true;
        }
        if (stay.getStatus() != ReservationStatus.CHECKED_IN
                || !booking.cancellable(now(), user.getRole() == Role.RECEPTIONIST)) {
            return false;
        }
        activities.cancel(bookingId);
        events.publishEvent(new AmountDueChanged(stay));
        return true;
    }

    /** For check-out: places booked for later, which the guest would pay for without using them. */
    @Transactional(readOnly = true)
    public int countUpcoming(Reservation stay) {
        LocalDateTime now = now();
        return (int) activities.bookingsOf(stay.getId()).stream()
                .filter(booking -> booking.cancellable(now, true))
                .count();
    }

    LocalDateTime now() {
        return LocalDateTime.now(hotels.get().timeZone());
    }

    private LocalDateTime leaving(Reservation stay) {
        Hotel hotel = hotels.get();
        return stay.getCheckOutDate().atTime(hotel.checkOutTime());
    }
}
