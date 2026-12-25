package com.staybase.reservation;

import com.staybase.account.Role;
import com.staybase.account.SignedInUser;
import com.staybase.guest.GuestService;
import com.staybase.hotel.HotelRepository;
import com.staybase.payment.PaymentService;
import com.staybase.review.ReviewService;
import com.staybase.shared.Choice;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The same booking pages for each role under its own path: guests see only their bookings, reception all of
 * them, and the manager all of them without changing any. SecurityConfig ties each path to its role.
 */
@Controller
public class ReservationController {

    private static final String GUEST = "/bookings";
    private static final String DESK = "/desk/bookings";
    private static final String MANAGER = "/manage/bookings";

    private final ReservationService reservations;
    private final PaymentService payments;
    private final GuestService guests;
    private final ReviewService reviews;
    private final HotelRepository hotels;
    private final MessageSource messages;

    public ReservationController(
            ReservationService reservations,
            PaymentService payments,
            GuestService guests,
            ReviewService reviews,
            HotelRepository hotels,
            MessageSource messages) {
        this.guests = guests;
        this.reviews = reviews;
        this.payments = payments;
        this.reservations = reservations;
        this.hotels = hotels;
        this.messages = messages;
    }

    @ModelAttribute("base")
    String base(@AuthenticationPrincipal SignedInUser user) {
        return bookingsPath(user);
    }

    public static String bookingsPath(SignedInUser user) {
        return switch (user.getRole()) {
            case GUEST -> GUEST;
            case RECEPTIONIST -> DESK;
            case MANAGER -> MANAGER;
        };
    }

    @GetMapping(GUEST)
    public String own(@AuthenticationPrincipal SignedInUser user, Model model) {
        model.addAttribute("bookings", reservations.ofGuest(user));
        return "bookings/list";
    }

    @GetMapping({DESK, MANAGER})
    public String all(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "") String text,
            @RequestParam(defaultValue = "0") int page,
            Locale locale,
            Model model) {
        ReservationStatus wanted = Arrays.stream(ReservationStatus.values())
                .filter(value -> value.name().equals(status))
                .findFirst()
                .orElse(null);
        var found = reservations.all(wanted, date(from), date(to), text, page);
        model.addAttribute("bookings", found.getContent());
        model.addAttribute("page", found.getNumber());
        model.addAttribute("more", found.hasNext());
        model.addAttribute("status", wanted);
        model.addAttribute("from", date(from));
        model.addAttribute("to", date(to));
        model.addAttribute("text", text);
        model.addAttribute(
                "statuses",
                Arrays.stream(ReservationStatus.values())
                        .map(value -> new Choice(value, messages.getMessage("booking.status." + value, null, locale)))
                        .toList());
        return "bookings/list";
    }

    @GetMapping({GUEST + "/{number}", DESK + "/{number}", MANAGER + "/{number}"})
    public String details(@PathVariable String number, @AuthenticationPrincipal SignedInUser user, Model model) {
        Reservation reservation = addBooking(number, user, model);
        model.addAttribute("review", reviews.of(reservation).orElse(null));
        model.addAttribute("canReview", reviews.open(reservation, user));
        if (user.getRole() == Role.RECEPTIONIST) {
            model.addAttribute("care", guests.care(reservation.getGuest()));
        }
        return "bookings/details";
    }

    @GetMapping({GUEST + "/{number}/change", DESK + "/{number}/change"})
    public String changeForm(@PathVariable String number, @AuthenticationPrincipal SignedInUser user, Model model) {
        model.addAttribute(
                "form", StayForm.of(reservations.details(number, user).reservation()));
        return changePage(number, user, model);
    }

    @GetMapping(
            value = {GUEST + "/{number}/change", DESK + "/{number}/change"},
            params = "checkIn")
    public String searchChange(
            @PathVariable String number,
            @Valid @ModelAttribute("form") StayForm form,
            BindingResult errors,
            @AuthenticationPrincipal SignedInUser user,
            Model model) {
        addOffers(number, form, errors, user, model);
        return changePage(number, user, model);
    }

    @PostMapping({GUEST + "/{number}/change", DESK + "/{number}/change"})
    public String change(
            @PathVariable String number,
            @Valid @ModelAttribute("form") StayForm form,
            BindingResult errors,
            @AuthenticationPrincipal SignedInUser user,
            Model model) {
        if (!errors.hasErrors()) {
            try {
                reservations.change(number, user, form);
                return "redirect:" + base(user) + "/" + number + "?changed";
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            } catch (PessimisticLockingFailureException busy) {
                errors.rejectValue("roomId", "stay.taken");
            }
        }
        addOffers(number, form, errors, user, model);
        return changePage(number, user, model);
    }

    @GetMapping({GUEST + "/{number}/cancel", DESK + "/{number}/cancel"})
    public String cancelForm(@PathVariable String number, @AuthenticationPrincipal SignedInUser user, Model model) {
        addBooking(number, user, model);
        return "bookings/cancel";
    }

    @PostMapping({GUEST + "/{number}/cancel", DESK + "/{number}/cancel"})
    public String cancel(@PathVariable String number, @AuthenticationPrincipal SignedInUser user) {
        String result = reservations.cancel(number, user) ? "?cancelled" : "?late";
        return "redirect:" + base(user) + "/" + number + result;
    }

    private void addOffers(String number, StayForm form, BindingResult errors, SignedInUser user, Model model) {
        boolean usable = !errors.hasFieldErrors("checkIn")
                && !errors.hasFieldErrors("checkOut")
                && !errors.hasFieldErrors("guests");
        if (!usable) {
            return;
        }
        try {
            List<RoomOffer> offers = reservations.searchForChange(number, user, form);
            model.addAttribute("offers", user.getRole() == Role.GUEST ? RoomOffer.grouped(offers) : offers);
        } catch (RuleException refused) {
            errors.rejectValue(refused.field(), refused.messageKey());
        }
    }

    private String changePage(String number, SignedInUser user, Model model) {
        addBooking(number, user, model);
        return "bookings/change";
    }

    private Reservation addBooking(String number, SignedInUser user, Model model) {
        BookingDetails booking = reservations.details(number, user);
        boolean reception = user.getRole() == Role.RECEPTIONIST;
        model.addAttribute("booking", booking);
        model.addAttribute("ledger", payments.ledger(number, user));
        model.addAttribute("canPayOnline", user.getRole() == Role.GUEST && payments.onlineAvailable());
        model.addAttribute("canChange", user.getRole() != Role.MANAGER && booking.changeable());
        model.addAttribute("canCancel", user.getRole() != Role.MANAGER && booking.cancellable(reception));
        model.addAttribute("canCheckIn", reception && booking.arrivalOpen());
        model.addAttribute("canMarkNoShow", reception && booking.absent());
        model.addAttribute("hotel", hotels.get());
        return booking.reservation();
    }

    /** A filter that cannot be read is ignored. */
    private static LocalDate date(String text) {
        try {
            return text == null || text.isBlank() ? null : LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
