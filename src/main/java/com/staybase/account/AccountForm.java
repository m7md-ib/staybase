package com.staybase.account;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Fields shared by guest registration and staff creation. */
public abstract class AccountForm {

    @NotBlank(message = "{form.required}")
    @Email(message = "{form.email}")
    @Size(max = 254, message = "{form.long}")
    private String email;

    @NotBlank(message = "{form.required}")
    private String phone;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = ContactDetails.email(email);
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = ContactDetails.phone(phone);
    }
}
