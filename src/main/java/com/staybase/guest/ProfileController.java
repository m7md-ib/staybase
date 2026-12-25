package com.staybase.guest;

import com.staybase.account.SignedInUser;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import java.util.Locale;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** A guest's own details. The note of the staff is never part of this page. */
@Controller
@RequestMapping("/profile")
public class ProfileController {

    private final GuestService guests;
    private final ProfileChoices choices;

    ProfileController(GuestService guests, ProfileChoices choices) {
        this.guests = guests;
        this.choices = choices;
    }

    @GetMapping
    public String profile(@AuthenticationPrincipal SignedInUser user, Locale locale, Model model) {
        model.addAttribute("form", guests.profile(guests.ofUser(user.getId())));
        return page(user, locale, model);
    }

    @PostMapping
    public String save(
            @Valid @ModelAttribute("form") ProfileForm form,
            BindingResult errors,
            @AuthenticationPrincipal SignedInUser user,
            Locale locale,
            Model model) {
        if (!errors.hasErrors()) {
            try {
                guests.saveProfile(user.getId(), form);
                return "redirect:/profile?saved";
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return page(user, locale, model);
    }

    private String page(SignedInUser user, Locale locale, Model model) {
        model.addAttribute("guest", guests.ofUser(user.getId()));
        choices.addTo(model, locale);
        return "account/profile";
    }
}
