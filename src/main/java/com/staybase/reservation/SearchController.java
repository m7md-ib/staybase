package com.staybase.reservation;

import com.staybase.hotel.HotelRepository;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Free rooms for anyone, without an account (F9). */
@Controller
public class SearchController {

    private final ReservationService reservations;
    private final HotelRepository hotels;

    public SearchController(ReservationService reservations, HotelRepository hotels) {
        this.reservations = reservations;
        this.hotels = hotels;
    }

    @GetMapping("/search")
    public String form(@ModelAttribute("form") StayForm form) {
        return "search";
    }

    @GetMapping(value = "/search", params = "checkIn")
    public String search(@Valid @ModelAttribute("form") StayForm form, BindingResult errors, Model model) {
        if (!errors.hasErrors()) {
            try {
                model.addAttribute("offers", RoomOffer.grouped(reservations.search(form)));
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        model.addAttribute("hotel", hotels.get());
        return "search";
    }
}
