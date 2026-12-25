package com.staybase.activity;

import com.staybase.shared.Names;
import java.math.BigDecimal;

/**
 * Something guests book a place for. It is switched off, never deleted, because old bookings name it.
 *
 * @param details what to know before booking; either language may be missing
 * @param price for one person, before tax
 */
public record Activity(Long id, Kind kind, Names names, Names details, BigDecimal price, boolean active) {

    public enum Kind {
        GYM,
        POOL,
        SPA,
        TOUR
    }
}
