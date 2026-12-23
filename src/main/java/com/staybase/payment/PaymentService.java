package com.staybase.payment;

import com.staybase.account.SignedInUser;
import com.staybase.hotel.HotelRepository;
import com.staybase.payment.Ledger.Return;
import com.staybase.payment.Payment.Kind;
import com.staybase.payment.Payment.Status;
import com.staybase.reservation.AmountDueChanged;
import com.staybase.reservation.BookingDetails;
import com.staybase.reservation.Reservation;
import com.staybase.reservation.ReservationService;
import com.staybase.reservation.ReservationStatus;
import com.staybase.shared.NotFoundException;
import com.staybase.shared.RuleException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Payments and refunds (F19, F20, F25).
 *
 * <p>Everything that changes the money of a booking locks the booking first. Payment results, changes,
 * cancellations and ended holds are therefore handled one after the other, whatever order they arrive in.
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository payments;
    private final ReservationService reservations;
    private final HotelRepository hotels;
    /** Null when no provider is set up: then guests book through reception only. */
    private final PaymentGateway gateway;

    private final TransactionTemplate transaction;

    PaymentService(
            PaymentRepository payments,
            ReservationService reservations,
            HotelRepository hotels,
            ObjectProvider<PaymentGateway> gateway,
            PlatformTransactionManager transactions) {
        this.payments = payments;
        this.reservations = reservations;
        this.hotels = hotels;
        this.gateway = gateway.getIfAvailable();
        this.transaction = new TransactionTemplate(transactions);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    public boolean onlineAvailable() {
        return gateway != null;
    }

    @Transactional(readOnly = true)
    public Ledger ledger(String number, SignedInUser user) {
        return ledger(reservations.details(number, user));
    }

    /**
     * Starts paying the open balance. The provider is called between two short transactions, so a slow
     * provider never keeps a booking locked.
     *
     * @return the provider's page
     */
    public String startCheckout(String number, SignedInUser guest) {
        if (gateway == null) {
            throw new NotFoundException();
        }
        Payment charge = transaction.execute(status -> {
            Reservation reservation = reservations.lock(number, guest);
            BigDecimal balance = ledger(reservations.details(reservation)).balance();
            if (balance.signum() == 0) {
                throw new RuleException("payment", "payment.nothing");
            }
            if (reservation.getStatus() == ReservationStatus.PENDING_PAYMENT
                    && reservation.getHoldExpiresAt().isBefore(Instant.now())) {
                throw new RuleException("payment", "payment.expired");
            }
            return payments.save(Payment.onlineCharge(
                    reservation.getId(), balance, UUID.randomUUID().toString()));
        });
        var checkout = gateway.start(
                charge.getIdempotencyKey(),
                charge.getAmount(),
                hotels.get().currency().getCurrencyCode(),
                "/bookings/" + number);
        transaction.executeWithoutResult(
                status -> payments.findById(charge.getId()).orElseThrow().setProviderReference(checkout.reference()));
        return checkout.url();
    }

    /** A result can arrive twice, late, or in the wrong order. Money we may not keep goes back at once. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void receive(String body, String signature) {
        if (gateway == null) {
            throw new NotFoundException();
        }
        PaymentGateway.Result result = gateway.read(body, signature);
        Long reservationId = payments.findReservationId(result.reference()).orElseThrow(NotFoundException::new);
        Reservation reservation = reservations.lock(reservationId);
        Payment charge = payments.findByProviderReference(result.reference()).orElseThrow();
        if (charge.getStatus() == Status.SUCCEEDED) {
            return;
        }
        if (!result.paid()) {
            charge.fail();
            return;
        }
        String currency = hotels.get().currency().getCurrencyCode();
        if (charge.getAmount().compareTo(result.amount()) != 0 || !currency.equals(result.currency())) {
            // Needs a person: the provider reports different money than we asked for.
            log.error("Payment {} was reported with a different amount or currency", charge.getId());
            throw new RuleException("payment", "payment.mismatch");
        }
        charge.succeed(result.cardLast4());
        BookingDetails booking = reservations.details(reservation);
        if (!booking.payable()) {
            payments.save(Payment.refundOf(
                    charge, charge.getAmount(), UUID.randomUUID().toString(), null));
            return;
        }
        refundOnlineExcess(booking);
        if (reservation.getStatus() == ReservationStatus.PENDING_PAYMENT
                && ledger(booking).balance().signum() == 0) {
            reservations.confirmPaid(reservation);
        }
    }

    /** Runs inside the change or cancellation. */
    @EventListener
    void amountDueChanged(AmountDueChanged event) {
        refundOnlineExcess(reservations.details(event.reservation()));
    }

    /** @param key made with the form, so sending the form twice records the money once */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void recordAtDesk(String number, DeskPaymentForm form, SignedInUser receptionist) {
        Reservation reservation = reservations.lock(number, receptionist);
        if (payments.existsByIdempotencyKey(form.getKey())) {
            return;
        }
        BigDecimal amount = form.getAmount();
        if (amount.stripTrailingZeros().scale() > hotels.get().moneyDigits()) {
            throw new RuleException("amount", "room.price.digits");
        }
        if (reservation.getStatus() == ReservationStatus.PENDING_PAYMENT) {
            throw new RuleException("amount", "payment.desk.pending");
        }
        if (amount.compareTo(ledger(reservations.details(reservation)).balance()) > 0) {
            throw new RuleException("amount", "payment.desk.more");
        }
        payments.save(
                Payment.deskCharge(reservation.getId(), form.getMethod(), amount, form.getKey(), receptionist.getId()));
    }

    /** Reception has handed back everything that was paid too much at the desk (D12). */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void recordDeskRefund(String number, SignedInUser receptionist) {
        Reservation reservation = reservations.lock(number, receptionist);
        for (Return part : ledger(reservations.details(reservation)).returns()) {
            if (part.charge().getMethod() != PaymentMethod.CARD_ONLINE) {
                payments.save(Payment.refundOf(
                        part.charge(), part.amount(), UUID.randomUUID().toString(), receptionist.getId()));
            }
        }
    }

    List<Payment> waitingRefunds() {
        return payments.findByKindAndStatusOrderById(Kind.REFUND, Status.PENDING);
    }

    /** Safe to repeat: the provider recognises the key. */
    void sendRefund(Payment refund) {
        if (gateway == null) {
            throw new IllegalStateException("No payment provider is set up");
        }
        Payment charge = payments.findById(refund.getRefundsPaymentId()).orElseThrow();
        String reference = gateway.refund(
                refund.getIdempotencyKey(),
                charge.getProviderReference(),
                refund.getAmount(),
                hotels.get().currency().getCurrencyCode());
        transaction.executeWithoutResult(status -> {
            Payment sent = payments.findById(refund.getId()).orElseThrow();
            sent.setProviderReference(reference);
            sent.succeed(charge.getCardLast4());
        });
    }

    private void refundOnlineExcess(BookingDetails booking) {
        for (Return part : ledger(booking).returns()) {
            if (part.charge().getMethod() == PaymentMethod.CARD_ONLINE) {
                payments.save(Payment.refundOf(
                        part.charge(), part.amount(), UUID.randomUUID().toString(), null));
            }
        }
    }

    private Ledger ledger(BookingDetails booking) {
        return new Ledger(
                payments.findByReservationIdOrderById(booking.reservation().getId()),
                booking.amountDue(),
                booking.payable());
    }
}
