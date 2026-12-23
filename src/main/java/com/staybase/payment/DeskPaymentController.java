package com.staybase.payment;

import com.staybase.account.SignedInUser;
import com.staybase.hotel.HotelRepository;
import com.staybase.shared.Choice;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.springframework.context.MessageSource;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** Cash and card payments taken or returned at the desk (F25, D12). */
@Controller
@RequestMapping("/desk/bookings/{number}")
public class DeskPaymentController {

    private final PaymentService payments;
    private final HotelRepository hotels;
    private final MessageSource messages;

    public DeskPaymentController(PaymentService payments, HotelRepository hotels, MessageSource messages) {
        this.payments = payments;
        this.hotels = hotels;
        this.messages = messages;
    }

    @GetMapping("/pay")
    public String form(
            @PathVariable String number, @AuthenticationPrincipal SignedInUser user, Locale locale, Model model) {
        model.addAttribute(
                "form", DeskPaymentForm.forBalance(payments.ledger(number, user).balance()));
        return page(number, user, locale, model);
    }

    @PostMapping("/pay")
    public String record(
            @PathVariable String number,
            @Valid @ModelAttribute("form") DeskPaymentForm form,
            BindingResult errors,
            @AuthenticationPrincipal SignedInUser user,
            Locale locale,
            Model model) {
        if (!errors.hasErrors()) {
            try {
                payments.recordAtDesk(number, form, user);
                return "redirect:/desk/bookings/" + number + "?recorded";
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return page(number, user, locale, model);
    }

    @PostMapping("/refund")
    public String refund(@PathVariable String number, @AuthenticationPrincipal SignedInUser user) {
        payments.recordDeskRefund(number, user);
        return "redirect:/desk/bookings/" + number + "?refunded";
    }

    private String page(String number, SignedInUser user, Locale locale, Model model) {
        List<Choice> methods = Stream.of(PaymentMethod.CASH, PaymentMethod.CARD_DESK)
                .map(method -> new Choice(method, messages.getMessage("payment.method." + method, null, locale)))
                .toList();
        model.addAttribute("methods", methods);
        model.addAttribute("number", number);
        model.addAttribute("ledger", payments.ledger(number, user));
        model.addAttribute("hotel", hotels.get());
        return "desk/pay";
    }
}
