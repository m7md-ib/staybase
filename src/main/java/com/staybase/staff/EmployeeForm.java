package com.staybase.staff;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public class EmployeeForm {

    @NotBlank(message = "{form.required}")
    @Size(max = 60, message = "{form.long}")
    private String firstName;

    @NotBlank(message = "{form.required}")
    @Size(max = 60, message = "{form.long}")
    private String lastName;

    @Size(max = 80, message = "{form.long}")
    private String jobTitle;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate birthDate;

    @NotNull(message = "{form.required}")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate hiredOn;

    @PositiveOrZero(message = "{employee.salary.invalid}")
    @Digits(integer = 7, fraction = 3, message = "{employee.salary.invalid}")
    private BigDecimal monthlySalary;

    static EmployeeForm of(EmployeeRecord employee, int moneyDigits) {
        var form = new EmployeeForm();
        form.firstName = employee.firstName();
        form.lastName = employee.lastName();
        form.jobTitle = employee.jobTitle();
        form.birthDate = employee.birthDate();
        form.hiredOn = employee.hiredOn();
        form.monthlySalary = employee.monthlySalary() == null
                ? null
                : employee.monthlySalary().setScale(moneyDigits, RoundingMode.HALF_UP);
        return form;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = textOrNull(firstName);
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = textOrNull(lastName);
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public void setJobTitle(String jobTitle) {
        this.jobTitle = textOrNull(jobTitle);
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public LocalDate getHiredOn() {
        return hiredOn;
    }

    public void setHiredOn(LocalDate hiredOn) {
        this.hiredOn = hiredOn;
    }

    public BigDecimal getMonthlySalary() {
        return monthlySalary;
    }

    public void setMonthlySalary(BigDecimal monthlySalary) {
        this.monthlySalary = monthlySalary;
    }

    static String textOrNull(String input) {
        return input == null || input.isBlank() ? null : input.strip();
    }
}
