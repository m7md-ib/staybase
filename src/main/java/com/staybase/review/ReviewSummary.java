package com.staybase.review;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** All reviews together. The average is rounded to one decimal place. */
public record ReviewSummary(int count, BigDecimal average) {

    public ReviewSummary {
        average = average.setScale(1, RoundingMode.HALF_UP);
    }
}
