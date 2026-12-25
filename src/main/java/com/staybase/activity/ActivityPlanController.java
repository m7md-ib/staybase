package com.staybase.activity;

import com.staybase.activity.Activity.Kind;
import com.staybase.hotel.HotelRepository;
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

/** The manager's activities and their sessions. */
@Controller
@RequestMapping("/manage/services/activities")
public class ActivityPlanController {

    private final ActivityService activities;
    private final HotelRepository hotels;
    private final MessageSource messages;

    ActivityPlanController(ActivityService activities, HotelRepository hotels, MessageSource messages) {
        this.activities = activities;
        this.hotels = hotels;
        this.messages = messages;
    }

    @GetMapping
    public String list(@ModelAttribute("form") ActivityForm form, Locale locale, Model model) {
        return listPage(locale, model);
    }

    @PostMapping
    public String add(
            @Valid @ModelAttribute("form") ActivityForm form, BindingResult errors, Locale locale, Model model) {
        return saved(null, form, errors) ? "redirect:/manage/services/activities?saved" : listPage(locale, model);
    }

    @GetMapping("/{id}")
    public String show(
            @PathVariable Long id, @ModelAttribute("times") SessionForm session, Locale locale, Model model) {
        return page(id, locale, model);
    }

    @PostMapping("/{id}")
    public String update(
            @PathVariable Long id,
            @Valid @ModelAttribute("form") ActivityForm form,
            BindingResult errors,
            @ModelAttribute("times") SessionForm session,
            Locale locale,
            Model model) {
        return saved(id, form, errors) ? back(id) : page(id, locale, model);
    }

    @PostMapping("/{id}/active")
    public String setActive(@PathVariable Long id, @RequestParam boolean value) {
        activities.setActive(id, value);
        return back(id);
    }

    /** A refused form leaves this address in the browser. Changing the language there opens it. */
    @GetMapping("/{id}/sessions")
    public String backToActivity(@PathVariable Long id) {
        return "redirect:/manage/services/activities/" + id;
    }

    @PostMapping("/{id}/sessions")
    public String addSessions(
            @PathVariable Long id,
            @Valid @ModelAttribute("times") SessionForm session,
            BindingResult errors,
            Locale locale,
            Model model) {
        if (!errors.hasErrors()) {
            try {
                activities.addSessions(id, session);
                return back(id);
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return page(id, locale, model);
    }

    @PostMapping("/{id}/sessions/{sessionId}/open")
    public String setOpen(@PathVariable Long id, @PathVariable long sessionId, @RequestParam boolean value) {
        activities.setOpen(id, sessionId, value);
        return back(id);
    }

    private boolean saved(Long id, ActivityForm form, BindingResult errors) {
        if (!errors.hasErrors()) {
            try {
                activities.save(id, form);
                return true;
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return false;
    }

    private static String back(Long id) {
        return "redirect:/manage/services/activities/" + id + "?saved";
    }

    private String listPage(Locale locale, Model model) {
        model.addAttribute("activities", activities.all());
        return withChoices("manage/activities", locale, model);
    }

    /** Two forms share the page. The one with mistakes is already in the model. */
    private String page(Long id, Locale locale, Model model) {
        Activity activity = activities.activity(id);
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", ActivityForm.of(activity, hotels.get().moneyDigits()));
        }
        model.addAttribute("activity", activity);
        model.addAttribute("sessions", activities.upcoming(id));
        model.addAttribute("min", hotels.get().today());
        return withChoices("manage/activity", locale, model);
    }

    private String withChoices(String view, Locale locale, Model model) {
        model.addAttribute("hotel", hotels.get());
        model.addAttribute(
                "kinds",
                Arrays.stream(Kind.values())
                        .map(kind -> new Choice(kind, messages.getMessage("activity.kind." + kind, null, locale)))
                        .toList());
        return view;
    }
}
