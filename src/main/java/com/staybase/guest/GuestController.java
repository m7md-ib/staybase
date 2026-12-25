package com.staybase.guest;

import com.staybase.account.AccountController;
import com.staybase.reservation.Reservation;
import com.staybase.reservation.ReservationService;
import com.staybase.reservation.ReservationStatus;
import com.staybase.review.ReviewService;
import com.staybase.shared.Choice;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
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
    private final ProfileChoices choices;
    private final ReservationService reservations;
    private final ReviewService reviews;
    private final MessageSource messages;

    GuestController(
            GuestService guests,
            ProfileChoices choices,
            ReservationService reservations,
            ReviewService reviews,
            MessageSource messages) {
        this.guests = guests;
        this.choices = choices;
        this.reservations = reservations;
        this.reviews = reviews;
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
        Guest guest = guests.guest(id);
        model.addAttribute("form", GuestForm.of(guest, guests.profile(guest)));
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
        choices.addTo(model, locale);
        if (id != null) {
            addHistory(id, model);
        }
        return "desk/guest-form";
    }

    private void addHistory(Long id, Model model) {
        List<Reservation> bookings = reservations.ofGuest(id);
        List<Reservation> finished = bookings.stream()
                .filter(booking -> booking.getStatus() == ReservationStatus.CHECKED_OUT)
                .toList();
        model.addAttribute("bookings", bookings);
        model.addAttribute("stays", finished.size());
        model.addAttribute(
                "nights",
                finished.stream()
                        .mapToLong(stay -> ChronoUnit.DAYS.between(stay.getCheckInDate(), stay.getCheckOutDate()))
                        .sum());
        model.addAttribute("reviews", reviews.ofGuest(id));
    }
}
