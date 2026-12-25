package com.staybase.roomservice;

import com.staybase.shared.Names;
import java.math.BigDecimal;

/**
 * Something a guest can order. Items are switched off, never deleted, because old orders name them.
 *
 * @param details for example what a dish contains; either language may be missing
 */
public record ServiceItem(Long id, Category category, Names names, Names details, BigDecimal price, boolean active) {

    public enum Category {
        FOOD,
        CLEANING,
        LAUNDRY,
        EXTRA
    }
}
