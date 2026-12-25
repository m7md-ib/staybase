package com.staybase.staff;

import com.staybase.hotel.Hotel;
import com.staybase.hotel.HotelRepository;
import com.staybase.shared.Choice;
import com.staybase.shared.RuleException;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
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

/** The record of one employee, for the manager only: details, salary, tasks and evaluations. */
@Controller
@RequestMapping("/manage/staff/{id}")
public class EmployeeController {

    private final StaffService staff;
    private final HotelRepository hotels;
    private final MessageSource messages;

    EmployeeController(StaffService staff, HotelRepository hotels, MessageSource messages) {
        this.staff = staff;
        this.hotels = hotels;
        this.messages = messages;
    }

    @GetMapping
    public String show(@PathVariable long id, Locale locale, Model model) {
        return page(id, locale, model);
    }

    @PostMapping
    public String save(
            @PathVariable long id,
            @Valid @ModelAttribute("form") EmployeeForm form,
            BindingResult errors,
            Locale locale,
            Model model) {
        if (!errors.hasErrors()) {
            try {
                staff.save(id, form);
                return back(id);
            } catch (RuleException refused) {
                errors.rejectValue(refused.field(), refused.messageKey());
            }
        }
        return page(id, locale, model);
    }

    /** A refused form leaves these addresses in the browser. Changing the language there opens them. */
    @GetMapping({"/tasks", "/evaluations"})
    public String backToEmployee(@PathVariable long id) {
        return "redirect:/manage/staff/" + id;
    }

    @PostMapping("/tasks")
    public String addTask(
            @PathVariable long id,
            @Valid @ModelAttribute("task") TaskForm task,
            BindingResult errors,
            Locale locale,
            Model model) {
        if (errors.hasErrors()) {
            return page(id, locale, model);
        }
        staff.addTask(id, task);
        return back(id);
    }

    @PostMapping("/tasks/{taskId}/done")
    public String setDone(@PathVariable long id, @PathVariable long taskId, @RequestParam boolean done) {
        staff.setDone(id, taskId, done);
        return back(id);
    }

    @PostMapping("/tasks/{taskId}/delete")
    public String deleteTask(@PathVariable long id, @PathVariable long taskId) {
        staff.deleteTask(id, taskId);
        return back(id);
    }

    @PostMapping("/evaluations")
    public String evaluate(
            @PathVariable long id,
            @Valid @ModelAttribute("evaluation") EvaluationForm evaluation,
            BindingResult errors,
            Locale locale,
            Model model) {
        if (errors.hasErrors()) {
            return page(id, locale, model);
        }
        staff.evaluate(id, evaluation);
        return back(id);
    }

    @PostMapping("/evaluations/{evaluationId}/delete")
    public String deleteEvaluation(@PathVariable long id, @PathVariable long evaluationId) {
        staff.deleteEvaluation(id, evaluationId);
        return back(id);
    }

    private static String back(long id) {
        return "redirect:/manage/staff/" + id + "?saved";
    }

    /** Three forms share the page. The one with mistakes is already in the model. */
    private String page(long id, Locale locale, Model model) {
        Hotel hotel = hotels.get();
        EmployeeRecord employee = staff.employee(id);
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", EmployeeForm.of(employee, hotel.moneyDigits()));
        }
        if (!model.containsAttribute("task")) {
            model.addAttribute("task", new TaskForm());
        }
        if (!model.containsAttribute("evaluation")) {
            model.addAttribute("evaluation", new EvaluationForm());
        }
        model.addAttribute("employee", employee);
        model.addAttribute("tasks", staff.tasks(id));
        model.addAttribute("evaluations", staff.evaluations(id));
        model.addAttribute("ratings", ratings(locale));
        model.addAttribute("hotel", hotel);
        return "manage/employee";
    }

    /** The best first. */
    private List<Choice> ratings(Locale locale) {
        return IntStream.rangeClosed(1, EvaluationForm.BEST)
                .mapToObj(step -> EvaluationForm.BEST + 1 - step)
                .map(rating -> new Choice(
                        rating, rating + " · " + messages.getMessage("evaluation.rating." + rating, null, locale)))
                .toList();
    }
}
