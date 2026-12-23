package com.staybase.room;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SeasonalRateRepository extends JpaRepository<SeasonalRate, Long> {

    @Query("SELECT s FROM SeasonalRate s JOIN FETCH s.roomType t ORDER BY s.firstNight, t.nameEn")
    List<SeasonalRate> findAllInOrder();

    /** Seasons of the type that include any night from first to last, both included. */
    @Query("""
            SELECT s FROM SeasonalRate s
            WHERE s.roomType.id = :typeId AND s.firstNight <= :last AND s.lastNight >= :first
            """)
    List<SeasonalRate> findOverlapping(Long typeId, LocalDate first, LocalDate last);

    /** The same for all types. */
    @Query("SELECT s FROM SeasonalRate s WHERE s.firstNight <= :last AND s.lastNight >= :first")
    List<SeasonalRate> findOverlapping(LocalDate first, LocalDate last);
}
