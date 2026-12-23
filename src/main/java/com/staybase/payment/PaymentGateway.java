package com.staybase.payment;

import java.math.BigDecimal;

/**
 * A payment provider with its own card page. Card numbers and CVV are typed there and never reach this
 * application (N17, N21).
 */
public interface PaymentGateway {

    /** @param url the provider's page to send the guest to */
    record Checkout(String reference, String url) {}

    /**
     * @param reference of the checkout it belongs to
     * @param cardLast4 null when the card was declined
     */
    record Result(String reference, boolean paid, BigDecimal amount, String currency, String cardLast4) {}

    class InvalidSignatureException extends RuntimeException {}

    /** @param returnPath page of this application to come back to */
    Checkout start(String idempotencyKey, BigDecimal amount, String currency, String returnPath);

    /** Reads a result the provider sent us, after checking that the provider really signed it. */
    Result read(String body, String signature);

    /**
     * Repeating a call with the same key gives the money back only once.
     *
     * @return the provider's reference of the refund
     */
    String refund(String idempotencyKey, String checkoutReference, BigDecimal amount, String currency);
}
