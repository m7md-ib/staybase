package com.staybase.reservation;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @Query("""
            SELECT r FROM Reservation r JOIN FETCH r.guest JOIN FETCH r.room m JOIN FETCH m.roomType
            WHERE r.bookingNumber = :number
            """)
    Optional<Reservation> findByNumber(String number);

    /** Changes and cancellations of one booking happen one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Reservation r WHERE r.bookingNumber = :number")
    Optional<Reservation> findAndLock(String number);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Reservation r WHERE r.id = :id")
    Optional<Reservation> findAndLock(Long id);

    @Query("SELECT r.id FROM Reservation r WHERE r.status = PENDING_PAYMENT AND r.holdExpiresAt <= :now")
    List<Long> findUnpaidSince(Instant now);

    @Query("SELECT COUNT(r) FROM Reservation r WHERE r.guest.id = :guestId AND r.status = PENDING_PAYMENT")
    long countUnpaidHolds(Long guestId);

    @Query("""
            SELECT r FROM Reservation r JOIN FETCH r.guest g JOIN FETCH r.room m JOIN FETCH m.roomType
            WHERE g.userId = :userId
            ORDER BY r.checkInDate DESC, r.id DESC
            """)
    List<Reservation> findOfUser(Long userId);

    @Query("""
            SELECT r FROM Reservation r JOIN FETCH r.guest g JOIN FETCH r.room m JOIN FETCH m.roomType
            WHERE g.id = :guestId
            ORDER BY r.checkInDate DESC, r.id DESC
            """)
    List<Reservation> findOfGuest(Long guestId);

    /** @param lastCheckIn also finds guests who were expected earlier and have not come */
    @Query("""
            SELECT r FROM Reservation r JOIN FETCH r.guest g JOIN FETCH r.room m JOIN FETCH m.roomType
            WHERE r.status = CONFIRMED AND r.checkInDate <= :lastCheckIn
            ORDER BY r.checkInDate, g.fullName, r.id
            """)
    List<Reservation> findExpected(LocalDate lastCheckIn);

    @Query("""
            SELECT r FROM Reservation r JOIN FETCH r.guest JOIN FETCH r.room m JOIN FETCH m.roomType
            WHERE r.status = CHECKED_IN
            ORDER BY r.checkOutDate, LENGTH(m.roomNumber), m.roomNumber
            """)
    List<Reservation> findStaying();

    @Query("""
            SELECT r FROM Reservation r JOIN FETCH r.guest g JOIN FETCH r.room m JOIN FETCH m.roomType
            WHERE (:status IS NULL OR r.status = :status)
                AND (:from IS NULL OR r.checkInDate >= :from)
                AND (:to IS NULL OR r.checkInDate <= :to)
                AND (:text = '' OR LOCATE(:text, g.fullName) > 0 OR r.bookingNumber = :text)
            ORDER BY r.checkInDate DESC, r.id DESC
            """)
    Slice<Reservation> search(ReservationStatus status, LocalDate from, LocalDate to, String text, Pageable page);
}
