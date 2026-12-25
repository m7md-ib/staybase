package com.staybase.review;

import java.time.Instant;

/** What a guest said about a finished stay. {@code comment} may be null. */
public record Review(
        long reservationId, String bookingNumber, String guestName, int rating, String comment, Instant createdAt) {

    /** For example "★★★★☆". Always shown next to the number, never alone. */
    public String stars() {
        return "★".repeat(rating) + "☆".repeat(ReviewForm.BEST - rating);
    }
}
