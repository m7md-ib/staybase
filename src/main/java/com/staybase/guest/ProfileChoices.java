package com.staybase.guest;

import com.staybase.shared.Choice;
import java.util.Arrays;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

/** The lists behind the select boxes of a guest's profile. */
@Component
class ProfileChoices {

    private final MessageSource messages;

    ProfileChoices(MessageSource messages) {
        this.messages = messages;
    }

    void addTo(Model model, Locale locale) {
        model.addAttribute("countries", Countries.choices(locale));
        model.addAttribute(
                "diets",
                Arrays.stream(Diet.values())
                        .map(diet -> new Choice(diet, messages.getMessage("guest.diet." + diet, null, locale)))
                        .toList());
    }
}
