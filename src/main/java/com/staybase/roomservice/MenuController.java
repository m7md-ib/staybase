package com.staybase.roomservice;

import com.staybase.account.Role;
import com.staybase.account.SignedInUser;
import com.staybase.hotel.HotelRepository;
import com.staybase.reservation.Reservation;
import com.staybase.reservation.ReservationService;
import com.staybase.reservation.ReservationStatus;
import com.staybase.shared.NotFoundException;
import com.staybase.shared.StayBaseProperties;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;

/** The dishes, for everyone, and the QR codes that open them. */
@Controller
public class MenuController {

    private final ServiceItemRepository items;
    private final ReservationService reservations;
    private final HotelRepository hotels;
    private final String baseUrl;

    MenuController(
            ServiceItemRepository items,
            ReservationService reservations,
            HotelRepository hotels,
            StayBaseProperties properties) {
        this.items = items;
        this.reservations = reservations;
        this.hotels = hotels;
        this.baseUrl = properties.baseUrl();
    }

    @GetMapping("/menu")
    public String menu(Model model) {
        model.addAttribute("dishes", dishes());
        model.addAttribute("hotel", hotels.get());
        return "services/menu";
    }

    @GetMapping("/menu/{id}")
    public String dish(@PathVariable Long id, @AuthenticationPrincipal SignedInUser user, Model model) {
        model.addAttribute("dish", dish(id));
        model.addAttribute("visitor", user == null);
        if (user != null && user.getRole() == Role.GUEST) {
            reservations.ofGuest(user).stream()
                    .filter(booking -> booking.getStatus() == ReservationStatus.CHECKED_IN)
                    .map(Reservation::getBookingNumber)
                    .findFirst()
                    .ifPresent(number -> model.addAttribute("stay", number));
        }
        model.addAttribute("hotel", hotels.get());
        return "services/dish";
    }

    @GetMapping(value = "/menu/{id}/qr", produces = "image/svg+xml")
    @ResponseBody
    public String code(@PathVariable Long id) {
        return DishCode.svg(baseUrl + "/menu/" + dish(id).id());
    }

    /** To print and put on the tables. */
    @GetMapping(value = "/manage/services/codes", produces = MediaType.TEXT_HTML_VALUE)
    public String codes(Model model) {
        model.addAttribute("dishes", dishes());
        model.addAttribute("address", baseUrl);
        model.addAttribute("onlyHere", baseUrl.contains("//localhost") || baseUrl.contains("//127."));
        return "manage/codes";
    }

    private List<ServiceItem> dishes() {
        return items.all().stream()
                .filter(item -> item.active() && item.category() == ServiceItem.Category.FOOD)
                .toList();
    }

    private ServiceItem dish(Long id) {
        return dishes().stream()
                .filter(item -> item.id().equals(id))
                .findFirst()
                .orElseThrow(NotFoundException::new);
    }
}
