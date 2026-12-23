package com.staybase.guest;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface GuestRepository extends JpaRepository<Guest, Long> {

    /** Any part of the name, email or phone. LOCATE treats % and _ as ordinary characters. */
    @Query("""
            SELECT g FROM Guest g
            WHERE LOCATE(:text, g.fullName) > 0 OR LOCATE(:text, g.email) > 0
                OR (:phone <> '' AND LOCATE(:phone, g.phone) > 0)
            ORDER BY g.id DESC
            """)
    List<Guest> search(String text, String phone, Limit limit);

    Optional<Guest> findByUserId(Long userId);

    List<Guest> findAllByOrderByIdDesc(Limit limit);
}
