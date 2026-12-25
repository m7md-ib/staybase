package com.staybase.stay;

import com.staybase.account.SignedInUser;
import com.staybase.activity.ActivityService;
import com.staybase.guest.GuestService;
import com.staybase.guest.IdType;
import com.staybase.hotel.HotelRepository;
import com.staybase.payment.PaymentService;
import com.staybase.reservation.BookingDetails;
import com.staybase.reservation.Reservation;
import com.staybase.reservation.ReservationController;
import com.staybase.reservation.ReservationService;
import com.staybase.reservation.ReservationStatus;
import com.staybase.room.Room;
import com.staybase.roomservice.RequestService;
import com.staybase.shared.Choice;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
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

/** Check-in, no-show and check-out at the desk, and the invoice for everyone who may see the booking. */
@Controller
public class StayController {

    private static final String BOOKING = "/desk/bookings/{number}";

    private final StayService stays;
    private final ReservationService reservations;
    private final PaymentService payments;
    private final GuestService guests;
    private final RequestService requests;
    private final ActivityService activities;
    private final HotelRepository hotels;
    private final MessageSource messages;

    public StayController(
            StayService stays,
            ReservationService reservations,
            PaymentService payments,
            GuestService guests,
            RequestService requests,
            ActivityService activities,
            HotelRepository hotels,
            MessageSource messages) {
        this.stays = stays;
        this.reservations = reservations;
        this.payments = payments;
        this.guests = guests;
        this.requests = requests;
        this.activities = activities;
        this.hotels = hotels;
        this.messages = messages;
    }

    @GetMapping(BOOKING + "/check-in")
    public String checkInForm(
            @PathVariable String number, @AuthenticationPrincipal SignedInUser user, Locale locale, Model model) {
        BookingDetails booking = reservations.details(number, user);
        if (!booking.arrivalOpen()) {
            return "redirect:" + page(number);
        }
        var form = new CheckInForm();
        form.setRoomId(booking.reservation().getRoom().getId());
        model.addAttribute("form", form);
        return checkInPage(booking, locale, model);
    }

    @PostMapping(BOOKING + "/check-in")
    public String checkIn(
            @PathVariable String number,
            @Valid @ModelAttribute("form") CheckInForm form,
            BindingResult errors,
            @AuthenticationPrincipal SignedInUser user,
            Locale locale,
            Model model) {
        if (!errors.hasErrors()) {
            try {
                stays.checkIn(number, form, user);
                return "redirect:" + page(number) + "?arrived";
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            } catch (PessimisticLockingFailureException busy) {
                errors.rejectValue("roomId", "stay.taken");
            }
        }
        return checkInPage(reservations.details(number, user), locale, model);
    }

    @PostMapping(BOOKING + "/no-show")
    public String noShow(@PathVariable String number, @AuthenticationPrincipal SignedInUser user) {
        return "redirect:" + page(number) + (stays.markNoShow(number, user) ? "?noshow" : "");
    }

    @GetMapping(BOOKING + "/check-out")
    public String checkOutPage(@PathVariable String number, @AuthenticationPrincipal SignedInUser user, Model model) {
        BookingDetails booking = reservations.details(number, user);
        if (booking.reservation().getStatus() != ReservationStatus.CHECKED_IN) {
            return "redirect:" + page(number);
        }
        addBill(booking, stays.draft(booking), user, model);
        model.addAttribute(
                "early", hotels.get().today().isBefore(booking.reservation().getCheckOutDate()));
        model.addAttribute("openRequests", requests.countOpen(booking.reservation()));
        model.addAttribute("openActivities", activities.countUpcoming(booking.reservation()));
        return "stay/check-out";
    }

    /** When refused, the check-out page itself says what is missing. */
    @PostMapping(BOOKING + "/check-out")
    public String checkOut(@PathVariable String number, @AuthenticationPrincipal SignedInUser user) {
        return "redirect:" + page(number) + (stays.checkOut(number, user) ? "/invoice?left" : "/check-out");
    }

    @GetMapping({"/bookings/{number}/invoice", BOOKING + "/invoice", "/manage/bookings/{number}/invoice"})
    public String invoice(@PathVariable String number, @AuthenticationPrincipal SignedInUser user, Model model) {
        BookingDetails booking = reservations.details(number, user);
        addBill(booking, stays.invoice(booking), user, model);
        return "stay/invoice";
    }

    @GetMapping({"/bookings/{number}/expenses", BOOKING + "/expenses", "/manage/bookings/{number}/expenses"})
    public String expenses(@PathVariable String number, @AuthenticationPrincipal SignedInUser user, Model model) {
        BookingDetails booking = reservations.details(number, user);
        String base = ReservationController.bookingsPath(user);
        ReservationStatus status = booking.reservation().getStatus();
        if (status != ReservationStatus.CHECKED_IN && status != ReservationStatus.CHECKED_OUT) {
            return "redirect:" + base + "/" + number;
        }
        model.addAttribute("reservation", booking.reservation());
        model.addAttribute("expenses", reservations.expenses(booking));
        model.addAttribute("hotel", hotels.get());
        model.addAttribute("base", base);
        return "stay/expenses";
    }

    private void addBill(BookingDetails booking, Invoice invoice, SignedInUser user, Model model) {
        model.addAttribute("invoice", invoice);
        model.addAttribute("reservation", booking.reservation());
        model.addAttribute("ledger", payments.ledger(booking.reservation().getBookingNumber(), user));
        model.addAttribute("hotel", hotels.get());
        model.addAttribute("base", ReservationController.bookingsPath(user));
    }

    private String checkInPage(BookingDetails booking, Locale locale, Model model) {
        Reservation reservation = booking.reservation();
        List<Room> ready = stays.readyRooms(reservation);
        model.addAttribute("reservation", reservation);
        model.addAttribute(
                "rooms",
                ready.stream()
                        .map(room -> new Choice(
                                room.getId(),
                                room.getRoomNumber() + " " + room.getRoomType().name(locale)))
                        .toList());
        model.addAttribute(
                "bookedRoomReady",
                ready.stream()
                        .anyMatch(room ->
                                room.getId().equals(reservation.getRoom().getId())));
        model.addAttribute("care", guests.care(reservation.getGuest()));
        model.addAttribute("idEnding", guests.idNumberEnding(reservation.getGuest()));
        model.addAttribute(
                "idTypes",
                Arrays.stream(IdType.values())
                        .map(type -> new Choice(type, messages.getMessage("guest.id." + type, null, locale)))
                        .toList());
        model.addAttribute("hotel", hotels.get());
        return "stay/check-in";
    }

    private static String page(String number) {
        return "/desk/bookings/" + number;
    }
}
