package com.staybase.roomservice;

import java.time.Instant;

/** Tells a guest that an order changed (F23). */
public record Notification(
        long id, String bookingNumber, RequestStatus status, String items, Instant createdAt, boolean unread) {}
