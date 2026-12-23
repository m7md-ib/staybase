package com.staybase.payment;

import com.staybase.payment.Payment.Kind;
import com.staybase.payment.Payment.Status;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByReservationIdOrderById(Long reservationId);

    /** Only the id, so the payment itself is read after its booking is locked. */
    @Query("SELECT p.reservationId FROM Payment p WHERE p.providerReference = :reference AND p.kind = CHARGE")
    Optional<Long> findReservationId(String reference);

    Optional<Payment> findByProviderReference(String reference);

    boolean existsByIdempotencyKey(String key);

    List<Payment> findByKindAndStatusOrderById(Kind kind, Status status);
}
