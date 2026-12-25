package com.staybase.roomservice;

import com.staybase.account.SignedInUser;
import com.staybase.hotel.HotelRepository;
import com.staybase.reservation.Reservation;
import com.staybase.reservation.ReservationController;
import com.staybase.reservation.ReservationService;
import com.staybase.reservation.ReservationStatus;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
import org.springframework.web.bind.annotation.ResponseBody;

/** Ordering for a room, reception's list of orders, and the guest's notifications. */
@Controller
public class RequestController {

    private final RequestService requests;
    private final ServiceItemRepository items;
    private final ReservationService reservations;
    private final HotelRepository hotels;

    RequestController(
            RequestService requests,
            ServiceItemRepository items,
            ReservationService reservations,
            HotelRepository hotels) {
        this.requests = requests;
        this.items = items;
        this.reservations = reservations;
        this.hotels = hotels;
    }

    @GetMapping({"/bookings/{number}/services", "/desk/bookings/{number}/services"})
    public String orderForm(@PathVariable String number, @AuthenticationPrincipal SignedInUser user, Model model) {
        Reservation reservation = reservations.details(number, user).reservation();
        if (reservation.getStatus() != ReservationStatus.CHECKED_IN) {
            return "redirect:" + ReservationController.bookingsPath(user) + "/" + number;
        }
        model.addAttribute("form", OrderForm.empty());
        return orderPage(reservation, user, model);
    }

    @PostMapping({"/bookings/{number}/services", "/desk/bookings/{number}/services"})
    public String order(
            @PathVariable String number,
            @Valid @ModelAttribute("form") OrderForm form,
            BindingResult errors,
            @AuthenticationPrincipal SignedInUser user,
            Model model) {
        if (!errors.hasErrors()) {
            try {
                requests.order(number, form, user);
                return "redirect:" + ReservationController.bookingsPath(user) + "/" + number + "/services?sent";
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return orderPage(reservations.details(number, user).reservation(), user, model);
    }

    @GetMapping("/desk/requests")
    public String list(@AuthenticationPrincipal SignedInUser user, Model model) {
        model.addAttribute("alerts", requests.alerts(user));
        model.addAttribute("open", requests.open());
        model.addAttribute("closed", requests.latestClosed());
        model.addAttribute("hotel", hotels.get());
        return "services/requests";
    }

    @PostMapping("/desk/requests/{id}/status")
    public String setStatus(
            @PathVariable long id, @RequestParam RequestStatus status, @AuthenticationPrincipal SignedInUser user) {
        requests.setStatus(id, status, user);
        return "redirect:/desk/requests";
    }

    /** The same orders as the kitchen sees them: what to cook, for which room, and what the guest must not eat. */
    @GetMapping("/desk/kitchen")
    public String kitchen(@AuthenticationPrincipal SignedInUser user, Model model) {
        model.addAttribute("alerts", requests.alerts(user));
        model.addAttribute("orders", requests.kitchen());
        model.addAttribute("hotel", hotels.get());
        return "services/kitchen";
    }

    @PostMapping("/desk/kitchen/{id}/status")
    public String setKitchenStatus(
            @PathVariable long id, @RequestParam RequestStatus status, @AuthenticationPrincipal SignedInUser user) {
        requests.setStatus(id, status, user);
        return "redirect:/desk/kitchen";
    }

    @GetMapping("/notifications")
    public String notifications(@AuthenticationPrincipal SignedInUser user, Locale locale, Model model) {
        model.addAttribute("notifications", requests.readNotifications(user, locale));
        model.addAttribute("hotel", hotels.get());
        return "services/notifications";
    }

    /** Asked for every few seconds by app.js. IdleSessionFilter keeps that from counting as activity. */
    @GetMapping("/alerts")
    @ResponseBody
    public Map<String, Integer> alerts(@AuthenticationPrincipal SignedInUser user) {
        return Map.of("count", requests.alerts(user));
    }

    private String orderPage(Reservation reservation, SignedInUser user, Model model) {
        Map<ServiceItem.Category, List<ServiceItem>> offered = items.all().stream()
                .filter(ServiceItem::active)
                .collect(Collectors.groupingBy(ServiceItem::category, TreeMap::new, Collectors.toList()));
        model.addAttribute("offered", offered);
        model.addAttribute("most", RequestService.MOST_OF_ONE_ITEM);
        model.addAttribute("reservation", reservation);
        model.addAttribute("requests", requests.of(reservation));
        model.addAttribute("base", ReservationController.bookingsPath(user));
        model.addAttribute("hotel", hotels.get());
        return "services/order";
    }
}
