package com.staybase.payment;

import com.staybase.payment.FakeGateway.Order;
import com.staybase.payment.PaymentGateway.InvalidSignatureException;
import com.staybase.payment.PaymentGateway.Result;
import com.staybase.shared.NotFoundException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** The fake provider's card page. It offers test cards to press and has no field for a card number. */
@Controller
@Profile("dev")
@RequestMapping("/fake-gateway")
class FakeGatewayController {

    private static final String GOOD_CARD = "4242";

    private final FakeGateway gateway;
    private final PaymentService payments;

    FakeGatewayController(FakeGateway gateway, PaymentService payments) {
        this.gateway = gateway;
        this.payments = payments;
    }

    @GetMapping
    String page(@ModelAttribute("order") Order order, @RequestParam String signature, Model model) {
        check(order, signature);
        model.addAttribute("signature", signature);
        model.addAttribute("hideLanguageSwitch", true);
        return "payment/fake-gateway";
    }

    @PostMapping
    String pay(@ModelAttribute("order") Order order, @RequestParam String signature, @RequestParam String card) {
        check(order, signature);
        boolean paid = GOOD_CARD.equals(card);
        String body = gateway.write(
                new Result(order.reference(), paid, order.amount(), order.currency(), paid ? card : null));
        payments.receive(body, gateway.sign(body));
        return "redirect:" + order.returnPath() + (paid ? "?paid" : "?declined");
    }

    /** Also after a restart, when old payment pages stop working. */
    private void check(Order order, String signature) {
        try {
            gateway.check(order, signature);
        } catch (InvalidSignatureException | NullPointerException edited) {
            throw new NotFoundException();
        }
    }
}
