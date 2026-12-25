package com.staybase.staff;

import com.staybase.account.SignedInUser;
import com.staybase.hotel.HotelRepository;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** An employee's own shifts and tasks. Salary and evaluations are never part of this page. */
@Controller
@RequestMapping("/desk/work")
public class WorkController {

    private final StaffService staff;
    private final HotelRepository hotels;

    WorkController(StaffService staff, HotelRepository hotels) {
        this.staff = staff;
        this.hotels = hotels;
    }

    @GetMapping
    public String show(@AuthenticationPrincipal SignedInUser user, Model model) {
        model.addAttribute("shifts", staff.nextShifts(user.getId()));
        model.addAttribute("tasks", staff.tasks(user.getId()));
        model.addAttribute("today", hotels.get().today());
        return "desk/work";
    }

    @PostMapping("/tasks/{taskId}/done")
    public String setDone(
            @PathVariable long taskId, @RequestParam boolean done, @AuthenticationPrincipal SignedInUser user) {
        staff.setDone(user.getId(), taskId, done);
        return "redirect:/desk/work";
    }
}
