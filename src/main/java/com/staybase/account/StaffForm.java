package com.staybase.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class StaffForm extends AccountForm {

    @NotBlank(message = "{form.required}")
    @Size(max = 60, message = "{form.long}")
    private String firstName;

    @NotBlank(message = "{form.required}")
    @Size(max = 60, message = "{form.long}")
    private String lastName;

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName == null ? null : firstName.strip();
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName == null ? null : lastName.strip();
    }
}
