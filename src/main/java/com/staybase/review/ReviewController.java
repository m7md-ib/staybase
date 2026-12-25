package com.staybase.review;

import com.staybase.account.SignedInUser;
import com.staybase.hotel.HotelRepository;
import com.staybase.reservation.Reservation;
import com.staybase.reservation.ReservationService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

/** The guest's review form and the manager's list. */
@Controller
public class ReviewController {

    private final ReviewService reviews;
    private final ReservationService reservations;
    private final HotelRepository hotels;

    ReviewController(ReviewService reviews, ReservationService reservations, HotelRepository hotels) {
        this.reviews = reviews;
        this.reservations = reservations;
        this.hotels = hotels;
    }

    @GetMapping("/bookings/{number}/review")
    public String form(
            @PathVariable String number,
            @ModelAttribute("form") ReviewForm form,
            @AuthenticationPrincipal SignedInUser user,
            Model model) {
        return page(number, user, model);
    }

    @PostMapping("/bookings/{number}/review")
    public String add(
            @PathVariable String number,
            @Valid @ModelAttribute("form") ReviewForm form,
            BindingResult errors,
            @AuthenticationPrincipal SignedInUser user,
            Model model) {
        if (errors.hasErrors()) {
            return page(number, user, model);
        }
        return "redirect:/bookings/" + number + (reviews.add(number, form, user) ? "?reviewed" : "");
    }

    @GetMapping("/manage/reviews")
    public String all(Model model) {
        model.addAttribute("summary", reviews.summary());
        model.addAttribute("reviews", reviews.latest());
        model.addAttribute("hotel", hotels.get());
        return "manage/reviews";
    }

    private String page(String number, SignedInUser user, Model model) {
        Reservation reservation = reservations.details(number, user).reservation();
        if (!reviews.open(reservation, user)) {
            return "redirect:/bookings/" + number;
        }
        model.addAttribute("reservation", reservation);
        return "bookings/review";
    }
}
