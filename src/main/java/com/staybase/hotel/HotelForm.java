package com.staybase.hotel;

import com.staybase.account.AccountForm;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalTime;
import org.springframework.format.annotation.DateTimeFormat;

public class HotelForm extends AccountForm {

    @NotBlank(message = "{form.required}")
    @Size(max = 120, message = "{form.long}")
    private String name;

    @NotBlank(message = "{form.required}")
    @Size(max = 255, message = "{form.long}")
    private String location;

    @NotNull(message = "{form.required}")
    @Min(value = 1, message = "{hotel.stars.range}")
    @Max(value = 5, message = "{hotel.stars.range}")
    private Integer stars;

    @NotNull(message = "{form.required}")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime checkInTime;

    @NotNull(message = "{form.required}")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime checkOutTime;

    @NotBlank(message = "{form.required}")
    private String currency;

    @NotNull(message = "{form.required}")
    @PositiveOrZero(message = "{hotel.tax.range}")
    @Digits(integer = 2, fraction = 2, message = "{hotel.tax.range}")
    private BigDecimal taxPercent;

    @NotBlank(message = "{form.required}")
    private String timeZone;

    static HotelForm of(Hotel hotel) {
        var form = new HotelForm();
        form.name = hotel.name();
        form.location = hotel.location();
        form.stars = hotel.stars();
        form.setEmail(hotel.email());
        form.setPhone(hotel.phone());
        form.checkInTime = hotel.checkInTime();
        form.checkOutTime = hotel.checkOutTime();
        form.currency = hotel.currency().getCurrencyCode();
        form.taxPercent = hotel.taxRate().movePointRight(2);
        form.timeZone = hotel.timeZone().getId();
        return form;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? null : name.strip();
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location == null ? null : location.strip();
    }

    public Integer getStars() {
        return stars;
    }

    public void setStars(Integer stars) {
        this.stars = stars;
    }

    public LocalTime getCheckInTime() {
        return checkInTime;
    }

    public void setCheckInTime(LocalTime checkInTime) {
        this.checkInTime = checkInTime;
    }

    public LocalTime getCheckOutTime() {
        return checkOutTime;
    }

    public void setCheckOutTime(LocalTime checkOutTime) {
        this.checkOutTime = checkOutTime;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public BigDecimal getTaxPercent() {
        return taxPercent;
    }

    public void setTaxPercent(BigDecimal taxPercent) {
        this.taxPercent = taxPercent;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }
}
