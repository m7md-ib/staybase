package com.staybase.room;

import jakarta.persistence.LockModeType;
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

    @Query("SELECT COUNT(r) > 0 FROM Room r WHERE r.roomNumber = :number AND (:exceptId IS NULL OR r.id <> :exceptId)")
    boolean numberTaken(String number, Long exceptId);
}
