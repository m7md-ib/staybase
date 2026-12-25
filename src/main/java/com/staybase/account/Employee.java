package com.staybase.account;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.LocalDate;

@Entity
public class Employee {

    @Id
    private Long userId;

    private String firstName;
    private String lastName;
    private String jobTitle;
    private LocalDate hiredOn;

    protected Employee() {}

    public Employee(Long userId, String firstName, String lastName, LocalDate hiredOn) {
        this.userId = userId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.hiredOn = hiredOn;
    }
}
