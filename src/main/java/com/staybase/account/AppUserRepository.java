package com.staybase.account;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmail(String email);

    Optional<AppUser> findByPhone(String phone);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    boolean existsByRole(Role role);

    /**
     * Counts one failure in a single statement, so simultaneous attempts are all counted. MySQL applies the
     * assignments in order: locked_until must come first because it reads the old counter.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = """
                    UPDATE app_user
                    SET locked_until = IF(failed_login_count + 1 >= :limit, :lockUntil, locked_until),
                        failed_login_count = IF(failed_login_count + 1 >= :limit, 0, failed_login_count + 1)
                    WHERE id = :id AND (locked_until IS NULL OR locked_until <= :now)
                    """)
    void recordFailedLogin(Long id, int limit, Instant now, Instant lockUntil);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE AppUser u SET u.failedLoginCount = 0, u.lockedUntil = NULL WHERE u.id = :id")
    void clearFailedLogins(Long id);

    @Query("""
            SELECT new com.staybase.account.StaffMember(
                u.id, e.firstName, e.lastName, e.jobTitle, u.email, u.phone, u.role, u.enabled)
            FROM Employee e JOIN AppUser u ON u.id = e.userId
            ORDER BY e.firstName, e.lastName
            """)
    List<StaffMember> findStaff();
}
