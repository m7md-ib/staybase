package com.staybase.account;

import java.nio.charset.StandardCharsets;
import org.springframework.validation.BindingResult;

final class PasswordRules {

    private static final int MIN_CHARACTERS = 10;
    /** bcrypt cannot use more than 72 bytes. */
    private static final int MAX_BYTES = 72;

    private PasswordRules() {}

    static void check(String password, String confirmation, BindingResult errors) {
        if (password == null || password.isBlank() || password.length() < MIN_CHARACTERS) {
            errors.rejectValue("password", "form.password.short");
        } else if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            errors.rejectValue("password", "form.password.long");
        } else if (!password.equals(confirmation)) {
            errors.rejectValue("confirmation", "form.password.different");
        }
    }
}
