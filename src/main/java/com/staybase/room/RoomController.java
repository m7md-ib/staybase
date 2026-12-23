package com.staybase.room;

import com.staybase.hotel.HotelRepository;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/manage/rooms")
public class RoomController {

    private final RoomService rooms;
    private final HotelRepository hotels;

    public RoomController(RoomService rooms, HotelRepository hotels) {
        this.rooms = rooms;
        this.hotels = hotels;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("rooms", rooms.rooms());
        model.addAttribute("noTypes", rooms.types().isEmpty());
        model.addAttribute("hotel", hotels.get());
        return "manage/rooms";
    }

    @GetMapping("/new")
    public String add(@ModelAttribute("form") RoomForm form, Locale locale, Model model) {
        return formPage(null, locale, model);
    }

    @GetMapping("/{id}")
    public String edit(@PathVariable Long id, Locale locale, Model model) {
        model.addAttribute("form", RoomForm.of(rooms.room(id), hotels.get().moneyDigits()));
        return formPage(id, locale, model);
    }

    @PostMapping("/new")
    public String create(
            @Valid @ModelAttribute("form") RoomForm form, BindingResult errors, Locale locale, Model model) {
        return save(null, form, errors, locale, model);
    }

    @PostMapping("/{id}")
    public String update(
            @PathVariable Long id,
            @Valid @ModelAttribute("form") RoomForm form,
            BindingResult errors,
            Locale locale,
            Model model) {
        return save(id, form, errors, locale, model);
    }

    @PostMapping("/{id}/out-of-service")
    public String setOutOfService(@PathVariable Long id, @RequestParam boolean value, RedirectAttributes nextPage) {
        if (!rooms.setOutOfService(id, value)) {
            return "redirect:/manage/rooms?occupied";
        }
        if (value) {
            nextPage.addFlashAttribute("upcoming", rooms.upcomingBookings(id));
        }
        return "redirect:/manage/rooms";
    }

    private String save(Long id, RoomForm form, BindingResult errors, Locale locale, Model model) {
        if (!errors.hasErrors()) {
            try {
                rooms.saveRoom(id, form);
                return "redirect:/manage/rooms?saved";
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return formPage(id, locale, model);
    }

    private String formPage(Long id, Locale locale, Model model) {
        model.addAttribute("roomId", id);
        model.addAttribute("types", RoomTypeController.choices(rooms.types(), locale));
        model.addAttribute("currency", hotels.get().currency().getCurrencyCode());
        return "manage/room-form";
    }
}
