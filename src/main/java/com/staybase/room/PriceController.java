package com.staybase.room;

import com.staybase.hotel.HotelRepository;
import com.staybase.shared.Choice;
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

/** Seasonal prices, and a page that shows what any stay would cost. */
@Controller
@RequestMapping("/manage/prices")
public class PriceController {

    private final PriceService prices;
    private final RoomService rooms;
    private final HotelRepository hotels;

    public PriceController(PriceService prices, RoomService rooms, HotelRepository hotels) {
        this.prices = prices;
        this.rooms = rooms;
        this.hotels = hotels;
    }

    @GetMapping
    public String list(@ModelAttribute("form") SeasonForm form, Locale locale, Model model) {
        return page(null, locale, model);
    }

    @GetMapping("/{id}")
    public String edit(@PathVariable Long id, Locale locale, Model model) {
        model.addAttribute("form", SeasonForm.of(prices.season(id)));
        return page(id, locale, model);
    }

    @PostMapping
    public String create(
            @Valid @ModelAttribute("form") SeasonForm form, BindingResult errors, Locale locale, Model model) {
        return save(null, form, errors, locale, model);
    }

    @PostMapping("/{id}")
    public String update(
            @PathVariable Long id,
            @Valid @ModelAttribute("form") SeasonForm form,
            BindingResult errors,
            Locale locale,
            Model model) {
        return save(id, form, errors, locale, model);
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id) {
        prices.deleteSeason(id);
        return "redirect:/manage/prices?deleted";
    }

    @GetMapping("/check")
    public String checkForm(@ModelAttribute("form") PriceCheckForm form, Locale locale, Model model) {
        return checkPage(locale, model);
    }

    @GetMapping(value = "/check", params = "roomId")
    public String check(
            @Valid @ModelAttribute("form") PriceCheckForm form, BindingResult errors, Locale locale, Model model) {
        if (!errors.hasErrors()) {
            try {
                model.addAttribute("price", prices.priceOf(form.getRoomId(), form.getCheckIn(), form.getCheckOut()));
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return checkPage(locale, model);
    }

    private String save(Long id, SeasonForm form, BindingResult errors, Locale locale, Model model) {
        if (!errors.hasErrors()) {
            try {
                prices.saveSeason(id, form);
                return "redirect:/manage/prices?saved";
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return page(id, locale, model);
    }

    private String page(Long id, Locale locale, Model model) {
        model.addAttribute("seasonId", id);
        model.addAttribute("seasons", prices.seasons());
        model.addAttribute("types", RoomTypeController.choices(rooms.types(), locale));
        return "manage/prices";
    }

    private String checkPage(Locale locale, Model model) {
        model.addAttribute(
                "rooms",
                rooms.rooms().stream()
                        .map(room -> new Choice(
                                room.getId(),
                                room.getRoomNumber() + " - "
                                        + room.getRoomType().name(locale)))
                        .toList());
        model.addAttribute("hotel", hotels.get());
        return "manage/price-check";
    }
}
