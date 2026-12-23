package com.staybase.roomservice;

import com.staybase.shared.Names;
import java.math.BigDecimal;

/** Something a guest can order. Items are switched off, never deleted, because old orders name them. */
public record ServiceItem(Long id, Category category, Names names, BigDecimal price, boolean active) {

    public enum Category {
        FOOD,
        CLEANING,
        LAUNDRY,
        EXTRA
    }
}
