package com.staybase.room;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.Locale;

public class RoomForm {

    @Pattern(regexp = "[\\p{L}0-9-]{1,10}", message = "{room.number.invalid}")
    private String roomNumber = "";

    @NotNull(message = "{form.required}")
    private Long roomTypeId;

    @NotNull(message = "{form.required}")
    @Min(value = -5, message = "{room.floor.range}")
    @Max(value = 200, message = "{room.floor.range}")
    private Integer floor;

    @NotNull(message = "{form.required}")
    @Min(value = 1, message = "{room.capacity.range}")
    @Max(value = 20, message = "{room.capacity.range}")
    private Integer capacity;

    @NotNull(message = "{form.required}")
    @Positive(message = "{room.price.positive}")
    @Digits(integer = 7, fraction = 3, message = "{room.price.digits}")
    private BigDecimal pricePerNight;

    public static RoomForm of(Room room, int moneyDigits) {
        var form = new RoomForm();
        form.roomNumber = room.getRoomNumber();
        form.roomTypeId = room.getRoomType().getId();
        form.floor = room.getFloor();
        form.capacity = room.getCapacity();
        form.pricePerNight = room.getPricePerNight().setScale(moneyDigits, RoundingMode.HALF_UP);
        return form;
    }

    public String getRoomNumber() {
        return roomNumber;
    }

    /** One stored form: 101a, 101A and the same number in Arabic digits are one room. */
    public void setRoomNumber(String input) {
        var number = new StringBuilder();
        for (char c : Normalizer.normalize(input == null ? "" : input.strip(), Normalizer.Form.NFKC)
                .toCharArray()) {
            number.append(Character.isDigit(c) ? (char) ('0' + Character.getNumericValue(c)) : c);
        }
        roomNumber = number.toString().toUpperCase(Locale.ROOT);
    }

    public Long getRoomTypeId() {
        return roomTypeId;
    }

    public void setRoomTypeId(Long roomTypeId) {
        this.roomTypeId = roomTypeId;
    }

    public Integer getFloor() {
        return floor;
    }

    public void setFloor(Integer floor) {
        this.floor = floor;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }

    public BigDecimal getPricePerNight() {
        return pricePerNight;
    }

    public void setPricePerNight(BigDecimal pricePerNight) {
        this.pricePerNight = pricePerNight;
    }
}
