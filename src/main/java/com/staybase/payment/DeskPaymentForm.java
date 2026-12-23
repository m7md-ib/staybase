package com.staybase.payment;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.UUID;

public class DeskPaymentForm {

    @NotNull(message = "{form.required}")
    @Positive(message = "{payment.positive}")
    @Digits(integer = 7, fraction = 3, message = "{room.price.digits}")
    private BigDecimal amount;

    @NotNull(message = "{form.required}")
    private PaymentMethod method;

    @NotNull
    @Pattern(regexp = "[0-9a-f-]{36}")
    private String key;

    static DeskPaymentForm forBalance(BigDecimal balance) {
        var form = new DeskPaymentForm();
        form.amount = balance;
        form.key = UUID.randomUUID().toString();
        return form;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public void setMethod(PaymentMethod method) {
        // Only the provider reports online payments.
        this.method = method == PaymentMethod.CARD_ONLINE ? null : method;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }
}
