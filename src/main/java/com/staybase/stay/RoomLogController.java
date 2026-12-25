package com.staybase.stay;

import com.staybase.account.Role;
import com.staybase.account.SignedInUser;
import com.staybase.hotel.Hotel;
import com.staybase.hotel.HotelRepository;
import com.staybase.reservation.ReservationController;
import com.staybase.room.Room;
import com.staybase.room.RoomLogEntry.Kind;
import com.staybase.room.RoomService;
import com.staybase.shared.Choice;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.springframework.context.MessageSource;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** One room now: its guest, and who cleaned or repaired it. Only the manager takes it out of service. */
@Controller
public class RoomLogController {

    private static final String DESK = "/desk/rooms/{id}";
    private static final String MANAGER = "/manage/rooms/{id}/log";

    private final RoomService rooms;
    private final RoomBoard board;
    private final HotelRepository hotels;
    private final MessageSource messages;

    RoomLogController(RoomService rooms, RoomBoard board, HotelRepository hotels, MessageSource messages) {
        this.rooms = rooms;
        this.board = board;
        this.hotels = hotels;
        this.messages = messages;
    }

    @GetMapping({DESK, MANAGER})
    public String show(
            @PathVariable Long id,
            @ModelAttribute("work") RoomWorkForm work,
            @ModelAttribute("outage") OutageForm outage,
            @AuthenticationPrincipal SignedInUser user,
            Locale locale,
            Model model) {
        return page(id, user, locale, model);
    }

    @PostMapping({DESK, MANAGER})
    public String record(
            @PathVariable Long id,
            @Valid @ModelAttribute("work") RoomWorkForm work,
            BindingResult errors,
            @ModelAttribute("outage") OutageForm outage,
            @AuthenticationPrincipal SignedInUser user,
            Locale locale,
            Model model) {
        if (!errors.hasErrors()) {
            try {
                rooms.recordWork(id, work.getKind(), work.getNote(), user.getId());
                return "redirect:" + path(id, user) + "?saved";
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return page(id, user, locale, model);
    }

    /** A refused form leaves this address in the browser. Changing the language there opens it. */
    @GetMapping("/manage/rooms/{id}/out-of-service")
    public String back(@PathVariable Long id) {
        return "redirect:/manage/rooms/" + id + "/log";
    }

    @PostMapping("/manage/rooms/{id}/out-of-service")
    public String setOutOfService(
            @PathVariable Long id,
            @Valid @ModelAttribute("outage") OutageForm outage,
            BindingResult errors,
            @ModelAttribute("work") RoomWorkForm work,
            @AuthenticationPrincipal SignedInUser user,
            Locale locale,
            Model model,
            RedirectAttributes nextPage) {
        if (!errors.hasErrors()) {
            try {
                rooms.setOutOfService(id, outage.isOut(), outage.getReason(), user.getId());
                if (outage.isOut()) {
                    nextPage.addFlashAttribute("upcoming", rooms.upcomingBookings(id));
                }
                return "redirect:" + path(id, user) + "?saved";
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return page(id, user, locale, model);
    }

    private String page(Long id, SignedInUser user, Locale locale, Model model) {
        Hotel hotel = hotels.get();
        Room room = rooms.room(id);
        model.addAttribute("card", board.cards(List.of(room), hotel.today()).getFirst());
        model.addAttribute("log", rooms.log(id));
        model.addAttribute(
                "kinds",
                Stream.of(Kind.CLEANED, Kind.REPAIRED)
                        .map(kind -> new Choice(kind, messages.getMessage("room.log." + kind, null, locale)))
                        .toList());
        model.addAttribute("hotel", hotel);
        model.addAttribute("isManager", user.getRole() == Role.MANAGER);
        model.addAttribute("self", path(id, user));
        model.addAttribute("bookings", ReservationController.bookingsPath(user));
        return "stay/room";
    }

    private static String path(Long id, SignedInUser user) {
        return user.getRole() == Role.MANAGER ? "/manage/rooms/" + id + "/log" : "/desk/rooms/" + id;
    }
}
