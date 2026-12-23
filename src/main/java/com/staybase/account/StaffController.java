package com.staybase.account;

import jakarta.validation.Valid;
import java.util.Locale;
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
@RequestMapping("/manage/staff")
public class StaffController {

    private final AccountService accounts;

    public StaffController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    public String list(@ModelAttribute("form") StaffForm form, Model model) {
        return page(model);
    }

    @PostMapping
    public String add(@Valid @ModelAttribute("form") StaffForm form, BindingResult errors, Locale locale, Model model) {
        AccountController.checkPhone(form, errors);
        if (!errors.hasErrors()) {
            try {
                accounts.addReceptionist(form, locale.getLanguage());
                return "redirect:/manage/staff?added";
            } catch (ContactTakenException taken) {
                errors.rejectValue(taken.field(), "form.taken");
            }
        }
        return page(model);
    }

    @PostMapping("/{id}/enabled")
    public String setEnabled(@PathVariable Long id, @RequestParam boolean enabled) {
        accounts.setReceptionistEnabled(id, enabled);
        return "redirect:/manage/staff";
    }

    private String page(Model model) {
        model.addAttribute("staff", accounts.staff());
        return "manage/staff";
    }
}
