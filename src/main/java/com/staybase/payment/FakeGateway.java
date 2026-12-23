package com.staybase.payment;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stands in for a payment provider in development and demos: no real card and no real money. It behaves
 * like one where it matters: its own page, signed results, and refunds that are safe to repeat.
 */
@Component
@Profile("dev")
class FakeGateway implements PaymentGateway {

    private static final String ALGORITHM = "HmacSHA256";

    private final JsonMapper json;
    /** New on every start, so there is no secret to configure or leak. */
    private final SecretKeySpec key;

    FakeGateway(JsonMapper json) {
        this.json = json;
        byte[] secret = new byte[32];
        new SecureRandom().nextBytes(secret);
        key = new SecretKeySpec(secret, ALGORITHM);
    }

    /** What the card page needs, carried in its address and signed so it cannot be edited. */
    record Order(String reference, BigDecimal amount, String currency, String returnPath) {}

    @Override
    public Checkout start(String idempotencyKey, BigDecimal amount, String currency, String returnPath) {
        var order = new Order("fake_" + idempotencyKey, amount, currency, returnPath);
        String url = UriComponentsBuilder.fromPath("/fake-gateway")
                .queryParam("reference", order.reference())
                .queryParam("amount", amount.toPlainString())
                .queryParam("currency", currency)
                .queryParam("returnPath", returnPath)
                .queryParam("signature", sign(order))
                .toUriString();
        return new Checkout(order.reference(), url);
    }

    @Override
    public Result read(String body, String signature) {
        check(body, signature);
        return json.readValue(body, Result.class);
    }

    @Override
    public String refund(String idempotencyKey, String checkoutReference, BigDecimal amount, String currency) {
        return "fake_refund_" + idempotencyKey;
    }

    void check(Order order, String signature) {
        check(text(order), signature);
    }

    String write(Result result) {
        return json.writeValueAsString(result);
    }

    String sign(String text) {
        try {
            var mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private String sign(Order order) {
        return sign(text(order));
    }

    private static String text(Order order) {
        return String.join(
                "\n", order.reference(), order.amount().toPlainString(), order.currency(), order.returnPath());
    }

    private void check(String text, String signature) {
        byte[] expected = sign(text).getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, signature.getBytes(StandardCharsets.UTF_8))) {
            throw new InvalidSignatureException();
        }
    }
}
