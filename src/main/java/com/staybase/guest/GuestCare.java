package com.staybase.guest;

/** What reception should know to look after a guest. Each part may be null. */
public record GuestCare(Diet diet, String allergies, String staffNote) {

    public boolean isEmpty() {
        return diet == null && allergies == null && staffNote == null;
    }
}
