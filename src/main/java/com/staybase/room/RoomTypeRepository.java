package com.staybase.room;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RoomTypeRepository extends JpaRepository<RoomType, Long> {

    List<RoomType> findAllByOrderByNameEn();

    /** Makes other transactions that ask for the same lock wait until this one ends. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM RoomType t WHERE t.id = :id")
    Optional<RoomType> findAndLock(Long id);

    @Query("SELECT COUNT(t) > 0 FROM RoomType t WHERE t.nameEn = :name AND (:exceptId IS NULL OR t.id <> :exceptId)")
    boolean englishNameTaken(String name, Long exceptId);

    @Query("SELECT COUNT(t) > 0 FROM RoomType t WHERE t.nameAr = :name AND (:exceptId IS NULL OR t.id <> :exceptId)")
    boolean arabicNameTaken(String name, Long exceptId);
}
