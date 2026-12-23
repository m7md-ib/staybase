package com.staybase.account;

import jakarta.validation.Valid;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Public account pages. Spring Security itself handles the login and logout submissions. */
@Controller
public class AccountController {

    private final AccountService accounts;
    private final PasswordLinkService links;

    public AccountController(AccountService accounts, PasswordLinkService links) {
        this.accounts = accounts;
        this.links = links;
    }

    @GetMapping("/login")
    public String login() {
        return "account/login";
    }

    @GetMapping("/register")
    public String registrationForm(@ModelAttribute("form") RegistrationForm form) {
        return "account/register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegistrationForm form, BindingResult errors, Locale locale) {
        PasswordRules.check(form.getPassword(), form.getConfirmation(), errors);
        checkPhone(form, errors);
        if (!errors.hasErrors()) {
            try {
                accounts.registerGuest(form, locale.getLanguage());
                return "redirect:/login?registered";
            } catch (ContactTakenException taken) {
                errors.rejectValue(taken.field(), "form.taken");
            }
        }
        return "account/register";
    }

    @GetMapping("/reset-password")
    public String resetRequestForm() {
        return "account/reset-request";
    }

    @PostMapping("/reset-password")
    public String requestReset(@RequestParam String email) {
        links.requestReset(email);
        return "redirect:/reset-password?sent";
    }

    @GetMapping("/reset-password/new")
    public String newPasswordForm(@ModelAttribute("form") NewPasswordForm form, Model model) {
        return newPasswordPage(links.isUsable(form.getToken()), model);
    }

    @PostMapping("/reset-password/new")
    public String changePassword(@ModelAttribute("form") NewPasswordForm form, BindingResult errors, Model model) {
        PasswordRules.check(form.getPassword(), form.getConfirmation(), errors);
        if (errors.hasErrors()) {
            return newPasswordPage(links.isUsable(form.getToken()), model);
        }
        return links.changePassword(form.getToken(), form.getPassword())
                ? "redirect:/login?changed"
                : newPasswordPage(false, model);
    }

    private static String newPasswordPage(boolean usable, Model model) {
        model.addAttribute("usable", usable);
        // Switching language would drop the token from the address.
        model.addAttribute("hideLanguageSwitch", true);
        return "account/reset-new";
    }

    public static void checkPhone(AccountForm form, BindingResult errors) {
        if (!errors.hasFieldErrors("phone") && !ContactDetails.isValidPhone(form.getPhone())) {
            errors.rejectValue("phone", "form.phone");
        }
    }
}
