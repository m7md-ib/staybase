package com.staybase.room;

import com.staybase.shared.Choice;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** One page: the list, and below it a form that adds a type or edits the chosen one. */
@Controller
@RequestMapping("/manage/room-types")
public class RoomTypeController {

    private final RoomService rooms;

    public RoomTypeController(RoomService rooms) {
        this.rooms = rooms;
    }

    static List<Choice> choices(List<RoomType> types, Locale locale) {
        return types.stream()
                .map(type -> new Choice(type.getId(), type.name(locale)))
                .toList();
    }

    @GetMapping
    public String list(@ModelAttribute("form") RoomTypeForm form, Model model) {
        return page(null, model);
    }

    @GetMapping("/{id}")
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("form", RoomTypeForm.of(rooms.type(id)));
        return page(id, model);
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") RoomTypeForm form, BindingResult errors, Model model) {
        return save(null, form, errors, model);
    }

    @PostMapping("/{id}")
    public String update(
            @PathVariable Long id,
            @Valid @ModelAttribute("form") RoomTypeForm form,
            BindingResult errors,
            Model model) {
        return save(id, form, errors, model);
    }

    private String save(Long id, RoomTypeForm form, BindingResult errors, Model model) {
        if (!errors.hasErrors()) {
            try {
                rooms.saveType(id, form);
                return "redirect:/manage/room-types?saved";
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return page(id, model);
    }

    private String page(Long id, Model model) {
        model.addAttribute("typeId", id);
        model.addAttribute("types", rooms.types());
        return "manage/room-types";
    }
}
