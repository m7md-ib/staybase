package com.staybase.payment;

import com.staybase.account.SignedInUser;
import com.staybase.hotel.HotelRepository;
import com.staybase.reservation.ReservationService;
import com.staybase.reservation.RoomOffer;
import com.staybase.reservation.StayForm;
import com.staybase.shared.NotFoundException;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

/** Guests book and pay by themselves (F10, F19). */
@Controller
public class OnlineBookingController {

    private final ReservationService reservations;
    private final PaymentService payments;
    private final HotelRepository hotels;

    public OnlineBookingController(ReservationService reservations, PaymentService payments, HotelRepository hotels) {
        this.reservations = reservations;
        this.payments = payments;
        this.hotels = hotels;
    }

    @GetMapping("/bookings/new")
    public String form(@Valid @ModelAttribute("form") StayForm form, BindingResult errors, Model model) {
        return page(form, errors, model);
    }

    @PostMapping("/bookings/new")
    public String book(
            @Valid @ModelAttribute("form") StayForm form,
            BindingResult errors,
            @AuthenticationPrincipal SignedInUser guest,
            Model model) {
        if (!payments.onlineAvailable()) {
            throw new NotFoundException();
        }
        if (!errors.hasErrors()) {
            try {
                String number = reservations.bookOnline(form, guest);
                return "redirect:" + payments.startCheckout(number, guest);
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            } catch (PessimisticLockingFailureException busy) {
                errors.rejectValue("roomId", "stay.taken");
            }
        }
        return page(form, errors, model);
    }

    @PostMapping("/bookings/{number}/pay")
    public String pay(@PathVariable String number, @AuthenticationPrincipal SignedInUser guest) {
        try {
            return "redirect:" + payments.startCheckout(number, guest);
        } catch (RuleException refused) {
            // The booking's own page shows why: already paid, or no longer held.
            return "redirect:/bookings/" + number;
        }
    }

    private String page(StayForm form, BindingResult errors, Model model) {
        if (!payments.onlineAvailable()) {
            throw new NotFoundException();
        }
        boolean usable = !errors.hasFieldErrors("checkIn")
                && !errors.hasFieldErrors("checkOut")
                && !errors.hasFieldErrors("guests");
        if (usable) {
            try {
                model.addAttribute("offers", RoomOffer.grouped(reservations.search(form)));
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        model.addAttribute("hotel", hotels.get());
        return "bookings/new";
    }
}
