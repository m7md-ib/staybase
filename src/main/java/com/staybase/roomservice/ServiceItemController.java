package com.staybase.roomservice;

import com.staybase.hotel.HotelRepository;
import com.staybase.roomservice.ServiceItem.Category;
import com.staybase.shared.Choice;
import com.staybase.shared.NotFoundException;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** The manager's list of food and services with prices (F26). Works like the room types page. */
@Controller
@RequestMapping("/manage/services")
public class ServiceItemController {

    private final ServiceItemRepository items;
    private final HotelRepository hotels;
    private final MessageSource messages;

    ServiceItemController(ServiceItemRepository items, HotelRepository hotels, MessageSource messages) {
        this.items = items;
        this.hotels = hotels;
        this.messages = messages;
    }

    @GetMapping
    public String list(@ModelAttribute("form") ServiceItemForm form, Locale locale, Model model) {
        return page(null, locale, model);
    }

    @GetMapping("/{id}")
    public String edit(@PathVariable Long id, Locale locale, Model model) {
        model.addAttribute("form", ServiceItemForm.of(item(id), hotels.get().moneyDigits()));
        return page(id, locale, model);
    }

    @PostMapping
    public String create(
            @Valid @ModelAttribute("form") ServiceItemForm form, BindingResult errors, Locale locale, Model model) {
        if (refused(form, errors)) {
            return page(null, locale, model);
        }
        items.add(form);
        return "redirect:/manage/services?saved";
    }

    /** A new price is for new orders only. */
    @PostMapping("/{id}")
    public String update(
            @PathVariable Long id,
            @Valid @ModelAttribute("form") ServiceItemForm form,
            BindingResult errors,
            Locale locale,
            Model model) {
        item(id);
        if (refused(form, errors)) {
            return page(id, locale, model);
        }
        items.update(id, form);
        return "redirect:/manage/services?saved";
    }

    @PostMapping("/{id}/active")
    public String setActive(@PathVariable Long id, @RequestParam boolean value) {
        items.setActive(item(id).id(), value);
        return "redirect:/manage/services?saved";
    }

    private boolean refused(ServiceItemForm form, BindingResult errors) {
        if (!errors.hasFieldErrors("price")
                && form.getPrice().stripTrailingZeros().scale() > hotels.get().moneyDigits()) {
            errors.rejectValue("price", "room.price.digits");
        }
        return errors.hasErrors();
    }

    private ServiceItem item(Long id) {
        return items.all().stream()
                .filter(item -> item.id().equals(id))
                .findFirst()
                .orElseThrow(NotFoundException::new);
    }

    private String page(Long id, Locale locale, Model model) {
        model.addAttribute("itemId", id);
        model.addAttribute("items", items.all());
        model.addAttribute("hotel", hotels.get());
        model.addAttribute(
                "categories",
                Arrays.stream(Category.values())
                        .map(value -> new Choice(value, messages.getMessage("service.category." + value, null, locale)))
                        .toList());
        return "manage/services";
    }
}
