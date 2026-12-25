package com.staybase.staff;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/** The same working hours on one or more days of a week. */
public class ShiftForm {

    @NotNull(message = "{form.required}")
    private Long employeeId;

    @NotEmpty(message = "{shift.days.missing}")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private List<LocalDate> days = List.of();

    @NotNull(message = "{form.required}")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime start;

    @NotNull(message = "{form.required}")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime end;

    LocalDateTime startOn(LocalDate day) {
        return day.atTime(start);
    }

    /** An end before the start means the next morning. */
    LocalDateTime endOn(LocalDate day) {
        return (end.isAfter(start) ? day : day.plusDays(1)).atTime(end);
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public List<LocalDate> getDays() {
        return days;
    }

    public void setDays(List<LocalDate> days) {
        this.days = days;
    }

    public LocalTime getStart() {
        return start;
    }

    public void setStart(LocalTime start) {
        this.start = start;
    }

    public LocalTime getEnd() {
        return end;
    }

    public void setEnd(LocalTime end) {
        this.end = end;
    }
}
