package com.staybase.hotel;

import com.staybase.account.AccountController;
import com.staybase.shared.Choice;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** The manager's page for the hotel itself. Saving it the first time sets the hotel up. */
@Controller
@RequestMapping("/manage/hotel")
public class HotelController {

    /** Amounts are stored with three decimals. */
    private static final int MOST_DIGITS = 3;

    private final HotelRepository hotels;

    public HotelController(HotelRepository hotels) {
        this.hotels = hotels;
    }

    @GetMapping
    public String edit(Locale locale, Model model) {
        model.addAttribute("form", hotels.find().map(HotelForm::of).orElseGet(HotelController::firstForm));
        return page(locale, model);
    }

    @PostMapping
    public String save(
            @Valid @ModelAttribute("form") HotelForm form, BindingResult errors, Locale locale, Model model) {
        AccountController.checkPhone(form, errors);
        if (!errors.hasFieldErrors("checkOutTime")
                && !errors.hasFieldErrors("checkInTime")
                && form.getCheckOutTime().isAfter(form.getCheckInTime())) {
            errors.rejectValue("checkOutTime", "hotel.times");
        }
        if (!errors.hasFieldErrors("currency")
                && currencies().stream()
                        .noneMatch(known -> known.getCurrencyCode().equals(form.getCurrency()))) {
            errors.rejectValue("currency", "form.required");
        }
        if (!errors.hasFieldErrors("timeZone") && !timeZones().contains(form.getTimeZone())) {
            errors.rejectValue("timeZone", "form.required");
        }
        if (!errors.hasErrors()) {
            try {
                hotels.save(form);
                return "redirect:/manage/hotel?saved";
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return page(locale, model);
    }

    private static HotelForm firstForm() {
        var form = new HotelForm();
        form.setCheckInTime(LocalTime.of(14, 0));
        form.setCheckOutTime(LocalTime.NOON);
        return form;
    }

    private static String page(Locale locale, Model model) {
        model.addAttribute(
                "currencies",
                currencies().stream()
                        .map(currency -> new Choice(
                                currency.getCurrencyCode(),
                                currency.getCurrencyCode() + " - " + currency.getDisplayName(locale)))
                        .toList());
        model.addAttribute(
                "timeZones",
                timeZones().stream().map(zone -> new Choice(zone, zone)).toList());
        return "manage/hotel";
    }

    private static List<Currency> currencies() {
        return Currency.getAvailableCurrencies().stream()
                .filter(currency ->
                        currency.getDefaultFractionDigits() >= 0 && currency.getDefaultFractionDigits() <= MOST_DIGITS)
                .sorted(Comparator.comparing(Currency::getCurrencyCode))
                .toList();
    }

    /** Cities such as Asia/Amman, and UTC. The others are old short names. */
    private static List<String> timeZones() {
        return ZoneId.getAvailableZoneIds().stream()
                .filter(zone -> zone.equals("UTC") || zone.contains("/") && !zone.startsWith("SystemV/"))
                .sorted()
                .toList();
    }
}
