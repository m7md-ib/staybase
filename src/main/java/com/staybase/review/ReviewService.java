package com.staybase.review;

import com.staybase.account.Role;
import com.staybase.account.SignedInUser;
import com.staybase.reservation.Reservation;
import com.staybase.reservation.ReservationService;
import com.staybase.reservation.ReservationStatus;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Guests review their own finished stays, once each. */
@Service
public class ReviewService {

    private final ReviewRepository reviews;
    private final ReservationService reservations;

    ReviewService(ReviewRepository reviews, ReservationService reservations) {
        this.reviews = reviews;
        this.reservations = reservations;
    }

    @Transactional(readOnly = true)
    public boolean open(Reservation reservation, SignedInUser user) {
        return user.getRole() == Role.GUEST
                && reservation.getStatus() == ReservationStatus.CHECKED_OUT
                && reviews.ofReservation(reservation.getId()).isEmpty();
    }

    /**
     * Locks the booking, so a form sent twice is saved once.
     *
     * @return false when this stay cannot be reviewed, or not any more
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean add(String number, ReviewForm form, SignedInUser user) {
        Reservation reservation = reservations.lock(number, user);
        if (!open(reservation, user)) {
            return false;
        }
        reviews.add(reservation.getId(), form);
        return true;
    }

    @Transactional(readOnly = true)
    public Optional<Review> of(Reservation reservation) {
        return reviews.ofReservation(reservation.getId());
    }

    /** By the id of the booking. */
    @Transactional(readOnly = true)
    public Map<Long, Review> ofGuest(long guestId) {
        return reviews.ofGuest(guestId).stream().collect(Collectors.toMap(Review::reservationId, review -> review));
    }

    @Transactional(readOnly = true)
    public List<Review> latest() {
        return reviews.latest();
    }

    @Transactional(readOnly = true)
    public ReviewSummary summary() {
        return reviews.summary();
    }
}
