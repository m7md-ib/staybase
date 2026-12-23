package com.staybase.room;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/** Changes the price of one room type between two nights, both included. */
@Entity
public class SeasonalRate {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    private RoomType roomType;

    private String name;
    private LocalDate firstNight;
    private LocalDate lastNight;
    private BigDecimal multiplier;

    /** Fill with {@link #update} before saving. */
    SeasonalRate() {}

    /** @param changePercent 20 makes nights 20% dearer, -10 makes them 10% cheaper */
    public void update(
            RoomType newType, String newName, LocalDate newFirst, LocalDate newLast, BigDecimal changePercent) {
        roomType = newType;
        name = newName;
        firstNight = newFirst;
        lastNight = newLast;
        multiplier = BigDecimal.ONE.add(changePercent.divide(HUNDRED, 4, RoundingMode.HALF_UP));
    }

    public boolean covers(LocalDate night) {
        return !night.isBefore(firstNight) && !night.isAfter(lastNight);
    }

    public BigDecimal getChangePercent() {
        BigDecimal percent =
                multiplier.subtract(BigDecimal.ONE).multiply(HUNDRED).stripTrailingZeros();
        return percent.setScale(Math.max(percent.scale(), 0), RoundingMode.UNNECESSARY);
    }

    public Long getId() {
        return id;
    }

    public RoomType getRoomType() {
        return roomType;
    }

    public String getName() {
        return name;
    }

    public LocalDate getFirstNight() {
        return firstNight;
    }

    public LocalDate getLastNight() {
        return lastNight;
    }

    public BigDecimal getMultiplier() {
        return multiplier;
    }
}
