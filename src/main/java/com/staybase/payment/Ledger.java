package com.staybase.payment;

import com.staybase.payment.Payment.Kind;
import com.staybase.payment.Payment.Status;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * What was paid and given back for one booking.
 *
 * @param payments all attempts, oldest first
 * @param due what the booking costs now
 * @param payable whether the booking still stands
 */
public record Ledger(List<Payment> payments, BigDecimal due, boolean payable) {

    /** Part of a charge to give back. */
    record Return(Payment charge, BigDecimal amount) {}

    public BigDecimal charged() {
        return sum(p -> p.getKind() == Kind.CHARGE && p.getStatus() == Status.SUCCEEDED);
    }

    /** Includes refunds on their way, so the same money is never given back twice. */
    public BigDecimal refunded() {
        return sum(p -> p.getKind() == Kind.REFUND && p.getStatus() != Status.FAILED);
    }

    /** Still to pay. Nothing can be collected for a booking that no longer stands. */
    public BigDecimal balance() {
        return payable ? due.subtract(kept()).max(BigDecimal.ZERO) : BigDecimal.ZERO;
    }

    /** Paid beyond what the booking costs now. */
    public BigDecimal excess() {
        return kept().subtract(due).max(BigDecimal.ZERO);
    }

    /** How to give the excess back: online cards first, because that needs nobody at the desk. */
    List<Return> returns() {
        var returns = new ArrayList<Return>();
        BigDecimal left = excess();
        for (boolean online : new boolean[] {true, false}) {
            for (Payment charge : payments) {
                if (left.signum() == 0) {
                    return returns;
                }
                if (charge.getKind() == Kind.CHARGE
                        && charge.getStatus() == Status.SUCCEEDED
                        && online == (charge.getMethod() == PaymentMethod.CARD_ONLINE)) {
                    BigDecimal part = left.min(refundable(charge));
                    if (part.signum() > 0) {
                        returns.add(new Return(charge, part));
                        left = left.subtract(part);
                    }
                }
            }
        }
        return returns;
    }

    private BigDecimal refundable(Payment charge) {
        return charge.getAmount()
                .subtract(sum(p -> charge.getId().equals(p.getRefundsPaymentId()) && p.getStatus() != Status.FAILED));
    }

    private BigDecimal kept() {
        return charged().subtract(refunded());
    }

    private BigDecimal sum(Predicate<Payment> wanted) {
        return payments.stream().filter(wanted).map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
