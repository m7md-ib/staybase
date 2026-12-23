package com.staybase.payment;

import com.staybase.payment.PaymentGateway.InvalidSignatureException;
import com.staybase.shared.NotFoundException;
import com.staybase.shared.RuleException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** The provider reports payment results here. Anything but 200 makes a provider send the result again. */
@RestController
class PaymentWebhookController {

    /** Anyone can send to this address, so a huge message must not fill the memory. */
    private static final int MAX_BYTES = 64 * 1024;

    private final PaymentService payments;

    PaymentWebhookController(PaymentService payments) {
        this.payments = payments;
    }

    @PostMapping("/webhooks/payment")
    ResponseEntity<Void> result(
            InputStream message, @RequestHeader(name = "Payment-Signature", defaultValue = "") String signature)
            throws IOException {
        byte[] body = message.readNBytes(MAX_BYTES + 1);
        if (body.length > MAX_BYTES) {
            return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).build();
        }
        try {
            payments.receive(new String(body, StandardCharsets.UTF_8), signature);
            return ResponseEntity.ok().build();
        } catch (InvalidSignatureException forged) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        } catch (NotFoundException unknown) {
            return ResponseEntity.notFound().build();
        } catch (RuleException mismatch) {
            return ResponseEntity.unprocessableContent().build();
        }
    }
}
