package com.staybase.stay;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;

import com.staybase.account.SignedInUser;
import com.staybase.hotel.Hotel;
import com.staybase.hotel.HotelRepository;
import com.staybase.reservation.Reservation;
import com.staybase.reservation.ReservationService;
import com.staybase.room.RoomService;
import java.time.LocalDate;
import java.util.List;
import java.util.TreeMap;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

/** Reception's start page: who arrives, who leaves, and the key rack with every room's state now. */
@Controller
public class DeskController {

    private final RoomService rooms;
    private final ReservationService reservations;
    private final HotelRepository hotels;

    public DeskController(RoomService rooms, ReservationService reservations, HotelRepository hotels) {
        this.rooms = rooms;
        this.reservations = reservations;
        this.hotels = hotels;
    }

    @GetMapping("/desk")
    public String board(Model model) {
        LocalDate today = hotels.find().map(Hotel::today).orElseGet(LocalDate::now);
        List<Reservation> staying = reservations.staying();
        List<Reservation> arrivals = reservations.expectedUntil(today);
        List<RoomCard> cards = RoomBoard.cards(rooms.rooms(), staying, arrivals, today);
        model.addAttribute(
                "floors", cards.stream().collect(groupingBy(card -> card.room().getFloor(), TreeMap::new, toList())));
        model.addAttribute("counts", cards.stream().collect(groupingBy(RoomCard::state, counting())));
        model.addAttribute("states", RoomCard.State.values());
        model.addAttribute("today", today);
        model.addAttribute("arrivals", arrivals);
        model.addAttribute(
                "departures",
                staying.stream()
                        .filter(booking -> !booking.getCheckOutDate().isAfter(today))
                        .toList());
        return "desk/home";
    }

    @PostMapping("/desk/rooms/{id}/clean")
    public String confirmClean(@PathVariable Long id, @AuthenticationPrincipal SignedInUser user) {
        rooms.confirmClean(id, user.getId());
        return "redirect:/desk";
    }
}
