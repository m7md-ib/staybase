package com.staybase.room;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import org.hibernate.annotations.DynamicUpdate;

/** Only changed columns are written, so editing details never overwrites a status set meanwhile. */
@Entity
@DynamicUpdate
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String roomNumber;

    @ManyToOne
    private RoomType roomType;

    private int floor;
    private int capacity;
    private BigDecimal pricePerNight;

    @Enumerated(EnumType.STRING)
    private RoomStatus status = RoomStatus.AVAILABLE;

    /** Fill with {@link #update} before saving. */
    Room() {}

    public void update(String newNumber, RoomType newType, int newFloor, int newCapacity, BigDecimal newPricePerNight) {
        roomNumber = newNumber;
        roomType = newType;
        floor = newFloor;
        capacity = newCapacity;
        pricePerNight = newPricePerNight;
    }

    public void setStatus(RoomStatus status) {
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public String getRoomNumber() {
        return roomNumber;
    }

    public RoomType getRoomType() {
        return roomType;
    }

    public int getFloor() {
        return floor;
    }

    public int getCapacity() {
        return capacity;
    }

    /** Before tax and before any seasonal change. */
    public BigDecimal getPricePerNight() {
        return pricePerNight;
    }

    public RoomStatus getStatus() {
        return status;
    }
}
