package com.staybase.stay;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toMap;

import com.staybase.hotel.Hotel;
import com.staybase.hotel.HotelRepository;
import com.staybase.reservation.Reservation;
import com.staybase.reservation.ReservationService;
import com.staybase.room.Room;
import com.staybase.room.RoomService;
import com.staybase.room.RoomStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.TreeMap;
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
        List<Room> all = rooms.rooms();
        model.addAttribute("floors", all.stream().collect(groupingBy(Room::getFloor, TreeMap::new, toList())));
        model.addAttribute("counts", all.stream().collect(groupingBy(Room::getStatus, counting())));
        model.addAttribute("statuses", RoomStatus.values());

        LocalDate today = hotels.find().map(Hotel::today).orElseGet(LocalDate::now);
        List<Reservation> staying = reservations.staying();
        model.addAttribute("today", today);
        model.addAttribute("arrivals", reservations.expectedUntil(today));
        model.addAttribute(
                "departures",
                staying.stream()
                        .filter(booking -> !booking.getCheckOutDate().isAfter(today))
                        .toList());
        model.addAttribute(
                "bookingByRoom",
                staying.stream().collect(toMap(booking -> booking.getRoom().getId(), Reservation::getBookingNumber)));
        return "desk/home";
    }

    @PostMapping("/desk/rooms/{id}/clean")
    public String confirmClean(@PathVariable Long id) {
        rooms.confirmClean(id);
        return "redirect:/desk";
    }
}
