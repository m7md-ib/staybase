package com.staybase.reservation;

import com.staybase.account.SignedInUser;
import com.staybase.guest.GuestService;
import com.staybase.hotel.HotelRepository;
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
import org.springframework.web.bind.annotation.RequestMapping;

/** Reception books a room for a guest (F10): dates first, then one of the free rooms. */
@Controller
@RequestMapping("/desk/guests/{guestId}/book")
public class DeskBookingController {

    private final ReservationService reservations;
    private final GuestService guests;
    private final HotelRepository hotels;

    public DeskBookingController(ReservationService reservations, GuestService guests, HotelRepository hotels) {
        this.reservations = reservations;
        this.guests = guests;
        this.hotels = hotels;
    }

    @GetMapping
    public String form(@PathVariable Long guestId, @ModelAttribute("form") StayForm form, Model model) {
        return page(guestId, model);
    }

    @GetMapping(params = "checkIn")
    public String search(
            @PathVariable Long guestId,
            @Valid @ModelAttribute("form") StayForm form,
            BindingResult errors,
            Model model) {
        addOffers(form, errors, model);
        return page(guestId, model);
    }

    @PostMapping
    public String book(
            @PathVariable Long guestId,
            @Valid @ModelAttribute("form") StayForm form,
            BindingResult errors,
            @AuthenticationPrincipal SignedInUser user,
            Model model) {
        if (!errors.hasErrors()) {
            try {
                return "redirect:/desk/bookings/" + reservations.bookAtDesk(guestId, form, user) + "?booked";
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            } catch (PessimisticLockingFailureException busy) {
                errors.rejectValue("roomId", "stay.taken");
            }
        }
        addOffers(form, errors, model);
        return page(guestId, model);
    }

    private void addOffers(StayForm form, BindingResult errors, Model model) {
        if (errors.hasFieldErrors("checkIn") || errors.hasFieldErrors("checkOut") || errors.hasFieldErrors("guests")) {
            return;
        }
        try {
            model.addAttribute("offers", reservations.search(form));
        } catch (RuleException refused) {
            errors.rejectValue(refused.field(), refused.messageKey());
        }
    }

    private String page(Long guestId, Model model) {
        model.addAttribute("guest", guests.guest(guestId));
        model.addAttribute("hotel", hotels.get());
        return "desk/book";
    }
}
