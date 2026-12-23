package com.staybase.payment;

import com.staybase.payment.PaymentGateway.InvalidSignatureException;
import com.staybase.shared.NotFoundException;
import com.staybase.shared.RuleException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** The provider reports payment results here. Anything but 200 makes a provider send the result again. */
@RestController
class PaymentWebhookController {

    private final PaymentService payments;

    PaymentWebhookController(PaymentService payments) {
        this.payments = payments;
    }

    @PostMapping("/webhooks/payment")
    ResponseEntity<Void> result(
            @RequestBody String body, @RequestHeader(name = "Payment-Signature", defaultValue = "") String signature) {
        try {
            payments.receive(body, signature);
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
