package com.staybase.staff;

import com.staybase.hotel.HotelRepository;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** The manager plans the shifts of a week. */
@Controller
@RequestMapping("/manage/staff/schedule")
public class ScheduleController {

    private final StaffService staff;
    private final HotelRepository hotels;

    ScheduleController(StaffService staff, HotelRepository hotels) {
        this.staff = staff;
        this.hotels = hotels;
    }

    @GetMapping
    public String show(
            @RequestParam(defaultValue = "") String week, @ModelAttribute("form") ShiftForm form, Model model) {
        return page(week(week), model);
    }

    @PostMapping
    public String add(
            @RequestParam(defaultValue = "") String week,
            @Valid @ModelAttribute("form") ShiftForm form,
            BindingResult errors,
            Model model) {
        Week shown = week(week);
        if (!errors.hasErrors()) {
            try {
                staff.addShifts(shown, form);
                return back(shown);
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return page(shown, model);
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable long id, @RequestParam(defaultValue = "") String week) {
        staff.deleteShift(id);
        return back(week(week));
    }

    private static String back(Week week) {
        return "redirect:/manage/staff/schedule?week=" + week.first() + "&saved";
    }

    private String page(Week week, Model model) {
        model.addAttribute("schedule", staff.schedule(week));
        model.addAttribute("employees", staff.activeEmployees());
        model.addAttribute("today", hotels.get().today());
        return "manage/schedule";
    }

    /** The week of any of its days. A date that cannot be read means this week. */
    private Week week(String day) {
        try {
            return Week.of(LocalDate.parse(day));
        } catch (DateTimeParseException unreadable) {
            return Week.of(hotels.get().today());
        }
    }
}
