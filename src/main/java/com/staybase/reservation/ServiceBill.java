package com.staybase.reservation;

import com.staybase.shared.Names;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Room service and activities on the bill of a stay. As with nights, prices are before tax and tax is rounded once. */
public record ServiceBill(List<Charge> charges, BigDecimal subtotal, BigDecimal tax, BigDecimal total) {

    public enum Kind {
        ORDER,
        ACTIVITY
    }

    public record Charge(Kind kind, Names names, int quantity, BigDecimal unitPrice) {

        public BigDecimal total() {
            return unitPrice.multiply(BigDecimal.valueOf(quantity));
        }
    }

    static ServiceBill of(List<Charge> charges, BigDecimal taxRate, int moneyDigits) {
        BigDecimal subtotal = charges.stream()
                .map(Charge::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(moneyDigits, RoundingMode.HALF_UP);
        BigDecimal tax = subtotal.multiply(taxRate).setScale(moneyDigits, RoundingMode.HALF_UP);
        return new ServiceBill(charges, subtotal, tax, subtotal.add(tax));
    }
}
