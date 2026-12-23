package com.staybase.report;

import com.staybase.hotel.HotelRepository;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

/** The manager's report. Opens with the last 30 days. */
@Controller
public class ReportController {

    private final ReportService reports;
    private final HotelRepository hotels;

    public ReportController(ReportService reports, HotelRepository hotels) {
        this.reports = reports;
        this.hotels = hotels;
    }

    @GetMapping("/manage/reports")
    public String latest(Model model) {
        var form = ReportForm.lastDays(hotels.get().today());
        model.addAttribute("form", form);
        model.addAttribute("report", reports.between(form.getFrom(), form.getTo()));
        return page(model);
    }

    @GetMapping(
            value = "/manage/reports",
            params = {"from", "to"})
    public String between(@Valid @ModelAttribute("form") ReportForm form, BindingResult errors, Model model) {
        if (!errors.hasErrors()) {
            try {
                model.addAttribute("report", reports.between(form.getFrom(), form.getTo()));
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return page(model);
    }

    private String page(Model model) {
        model.addAttribute("hotel", hotels.get());
        return "manage/reports";
    }
}
