package com.staybase.staff;

import java.time.LocalDate;

/** {@code dueOn} may be null. */
public record StaffTask(long id, String title, LocalDate dueOn, boolean done) {

    public boolean late(LocalDate today) {
        return !done && dueOn != null && dueOn.isBefore(today);
    }
}
