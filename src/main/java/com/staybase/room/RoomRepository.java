package com.staybase.room;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RoomRepository extends JpaRepository<Room, Long> {

    /** By floor, then number: 99 comes before 101. */
    @Query("SELECT r FROM Room r JOIN FETCH r.roomType ORDER BY r.floor, LENGTH(r.roomNumber), r.roomNumber")
    List<Room> findAllInOrder();

    /** Locks the room, so its status cannot change between reading and writing it. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Room r WHERE r.id = :id")
    Optional<Room> findAndLock(Long id);

    /**
     * Rooms in service, large enough, with every night from check-in up to check-out free.
     *
     * @param exceptReservationId a booking being changed, whose own nights do not count; 0 for none
     */
    @Query(nativeQuery = true, value = """
            SELECT r.* FROM room r
            WHERE r.status <> 'OUT_OF_SERVICE' AND r.capacity >= :guests
                AND NOT EXISTS (
                    SELECT 1 FROM reservation_night n
                    WHERE n.room_id = r.id AND n.blocks_room = 1 AND n.stay_date >= :checkIn
                        AND n.stay_date < :checkOut AND n.reservation_id <> :exceptReservationId)
            ORDER BY r.capacity, r.price_per_night, LENGTH(r.room_number), r.room_number
            """)
    List<Room> findFree(LocalDate checkIn, LocalDate checkOut, int guests, long exceptReservationId);

    @Query(nativeQuery = true, value = """
            SELECT COUNT(*) FROM reservation_night
            WHERE room_id = :roomId AND blocks_room = 1 AND stay_date >= :checkIn AND stay_date < :checkOut
                AND reservation_id <> :exceptReservationId
            """)
    long countTakenNights(Long roomId, LocalDate checkIn, LocalDate checkOut, long exceptReservationId);

    @Query(nativeQuery = true, value = """
            SELECT COUNT(DISTINCT reservation_id) FROM reservation_night
            WHERE room_id = :roomId AND blocks_room = 1 AND stay_date >= :from
            """)
    long countBookingsFrom(Long roomId, LocalDate from);

    @Query(nativeQuery = true, value = """
            SELECT COALESCE(MAX(v.guest_count), 0) FROM reservation v JOIN reservation_night n
                ON n.reservation_id = v.id
            WHERE n.room_id = :roomId AND n.blocks_room = 1 AND n.stay_date >= :from
            """)
    int largestPartyFrom(Long roomId, LocalDate from);

    @Query("SELECT COUNT(r) > 0 FROM Room r WHERE r.roomNumber = :number AND (:exceptId IS NULL OR r.id <> :exceptId)")
    boolean numberTaken(String number, Long exceptId);
}
