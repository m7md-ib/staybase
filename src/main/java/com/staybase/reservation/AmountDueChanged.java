package com.staybase.reservation;

/** Published inside the transaction that changes or cancels a booking, so refunds are recorded with it. */
public record AmountDueChanged(Reservation reservation) {}
