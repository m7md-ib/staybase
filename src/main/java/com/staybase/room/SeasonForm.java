package com.staybase.room;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public class SeasonForm {

    @NotBlank(message = "{form.required}")
    @Size(max = 80, message = "{form.long}")
    private String name;

    @NotNull(message = "{form.required}")
    private Long roomTypeId;

    @NotNull(message = "{form.required}")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate firstNight;

    @NotNull(message = "{form.required}")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate lastNight;

    @NotNull(message = "{form.required}")
    @DecimalMin(value = "-90", message = "{season.change.range}")
    @DecimalMax(value = "500", message = "{season.change.range}")
    @Digits(integer = 3, fraction = 2, message = "{season.change.range}")
    private BigDecimal changePercent;

    public static SeasonForm of(SeasonalRate season) {
        var form = new SeasonForm();
        form.name = season.getName();
        form.roomTypeId = season.getRoomType().getId();
        form.firstNight = season.getFirstNight();
        form.lastNight = season.getLastNight();
        form.changePercent = season.getChangePercent();
        return form;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? null : name.strip();
    }

    public Long getRoomTypeId() {
        return roomTypeId;
    }

    public void setRoomTypeId(Long roomTypeId) {
        this.roomTypeId = roomTypeId;
    }

    public LocalDate getFirstNight() {
        return firstNight;
    }

    public void setFirstNight(LocalDate firstNight) {
        this.firstNight = firstNight;
    }

    public LocalDate getLastNight() {
        return lastNight;
    }

    public void setLastNight(LocalDate lastNight) {
        this.lastNight = lastNight;
    }

    public BigDecimal getChangePercent() {
        return changePercent;
    }

    public void setChangePercent(BigDecimal changePercent) {
        this.changePercent = changePercent;
    }
}
