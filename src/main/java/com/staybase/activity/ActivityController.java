package com.staybase.activity;

import com.staybase.account.Role;
import com.staybase.account.SignedInUser;
import com.staybase.hotel.HotelRepository;
import com.staybase.reservation.Reservation;
import com.staybase.reservation.ReservationController;
import com.staybase.reservation.ReservationService;
import com.staybase.reservation.ReservationStatus;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Booking places for a stay, and reception's list of who takes part on a day. */
@Controller
public class ActivityController {

    private static final String GUEST = "/bookings/{number}/activities";
    private static final String DESK = "/desk/bookings/{number}/activities";

    private final ActivityService activities;
    private final ReservationService reservations;
    private final HotelRepository hotels;

    ActivityController(ActivityService activities, ReservationService reservations, HotelRepository hotels) {
        this.activities = activities;
        this.reservations = reservations;
        this.hotels = hotels;
    }

    @GetMapping({GUEST, DESK})
    public String show(@PathVariable String number, @AuthenticationPrincipal SignedInUser user, Model model) {
        Reservation stay = reservations.details(number, user).reservation();
        if (stay.getStatus() != ReservationStatus.CHECKED_IN) {
            return "redirect:" + ReservationController.bookingsPath(user) + "/" + number;
        }
        model.addAttribute("form", PlacesForm.empty());
        return page(stay, user, model);
    }

    @PostMapping({GUEST, DESK})
    public String book(
            @PathVariable String number,
            @Valid @ModelAttribute("form") PlacesForm form,
            BindingResult errors,
            @AuthenticationPrincipal SignedInUser user,
            Model model) {
        if (!errors.hasErrors()) {
            try {
                activities.book(number, form, user);
                return "redirect:" + path(number, user) + "?booked";
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return page(reservations.details(number, user).reservation(), user, model);
    }

    @PostMapping({GUEST + "/{id}/cancel", DESK + "/{id}/cancel"})
    public String cancel(
            @PathVariable String number, @PathVariable long id, @AuthenticationPrincipal SignedInUser user) {
        return "redirect:" + path(number, user) + (activities.cancel(number, id, user) ? "?cancelled" : "?late");
    }

    @GetMapping("/desk/activities")
    public String day(@RequestParam(defaultValue = "") String day, Model model) {
        LocalDate shown = day(day);
        model.addAttribute("day", shown);
        model.addAttribute("sessions", activities.on(shown));
        model.addAttribute(
                "people",
                activities.bookedOn(shown).stream().collect(Collectors.groupingBy(ActivityBooking::sessionId)));
        return "activities/day";
    }

    private String page(Reservation stay, SignedInUser user, Model model) {
        model.addAttribute("reservation", stay);
        model.addAttribute(
                "days",
                activities.offeredTo(stay).stream()
                        .collect(Collectors.groupingBy(Session::day, TreeMap::new, Collectors.toList())));
        model.addAttribute("booked", activities.of(stay));
        model.addAttribute("now", activities.now());
        model.addAttribute("byReception", user.getRole() == Role.RECEPTIONIST);
        model.addAttribute("base", ReservationController.bookingsPath(user));
        model.addAttribute("hotel", hotels.get());
        return "activities/stay";
    }

    /** A date that cannot be read means today. */
    private LocalDate day(String day) {
        try {
            return LocalDate.parse(day);
        } catch (DateTimeParseException unreadable) {
            return hotels.get().today();
        }
    }

    private static String path(String number, SignedInUser user) {
        return ReservationController.bookingsPath(user) + "/" + number + "/activities";
    }
}
