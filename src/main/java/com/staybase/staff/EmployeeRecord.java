package com.staybase.staff;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Period;

/** For the manager only: it holds the salary. Job, birth date and salary may be null. */
public record EmployeeRecord(
        long id,
        String firstName,
        String lastName,
        String jobTitle,
        LocalDate birthDate,
        LocalDate hiredOn,
        BigDecimal monthlySalary) {

    private static final BigDecimal MONTHS = BigDecimal.valueOf(12);

    public String name() {
        return firstName + " " + lastName;
    }

    public Integer age(LocalDate today) {
        return birthDate == null ? null : Period.between(birthDate, today).getYears();
    }

    public BigDecimal annualSalary() {
        return monthlySalary == null ? null : monthlySalary.multiply(MONTHS);
    }
}
