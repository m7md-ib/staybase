package com.staybase.guest;

import com.staybase.account.AccountController;
import com.staybase.shared.Choice;
import com.staybase.shared.RuleException;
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

@Controller
@RequestMapping("/desk/guests")
public class GuestController {

    private final GuestService guests;
    private final MessageSource messages;

    public GuestController(GuestService guests, MessageSource messages) {
        this.guests = guests;
        this.messages = messages;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String text, Model model) {
        model.addAttribute("text", text);
        model.addAttribute("guests", guests.search(text));
        return "desk/guests";
    }

    @GetMapping("/new")
    public String add(@ModelAttribute("form") GuestForm form, Locale locale, Model model) {
        return formPage(null, locale, model);
    }

    @GetMapping("/{id}")
    public String edit(@PathVariable Long id, Locale locale, Model model) {
        model.addAttribute("form", GuestForm.of(guests.guest(id)));
        return formPage(id, locale, model);
    }

    @PostMapping("/new")
    public String create(
            @Valid @ModelAttribute("form") GuestForm form, BindingResult errors, Locale locale, Model model) {
        return save(null, form, errors, locale, model);
    }

    @PostMapping("/{id}")
    public String update(
            @PathVariable Long id,
            @Valid @ModelAttribute("form") GuestForm form,
            BindingResult errors,
            Locale locale,
            Model model) {
        return save(id, form, errors, locale, model);
    }

    private String save(Long id, GuestForm form, BindingResult errors, Locale locale, Model model) {
        AccountController.checkPhone(form, errors);
        if (!errors.hasErrors()) {
            try {
                return "redirect:/desk/guests/" + guests.save(id, form) + "?saved";
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return formPage(id, locale, model);
    }

    private String formPage(Long id, Locale locale, Model model) {
        model.addAttribute("guestId", id);
        model.addAttribute("idEnding", id == null ? null : guests.idNumberEnding(guests.guest(id)));
        model.addAttribute(
                "idTypes",
                Arrays.stream(IdType.values())
                        .map(type -> new Choice(type, messages.getMessage("guest.id." + type, null, locale)))
                        .toList());
        return "desk/guest-form";
    }
}
