package com.staybase.staff;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public class TaskForm {

    @NotBlank(message = "{form.required}")
    @Size(max = 200, message = "{form.long}")
    private String title;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dueOn;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = EmployeeForm.textOrNull(title);
    }

    public LocalDate getDueOn() {
        return dueOn;
    }

    public void setDueOn(LocalDate dueOn) {
        this.dueOn = dueOn;
    }
}
