package com.staybase.account;

public enum Role {
    GUEST("/bookings"),
    RECEPTIONIST("/desk"),
    MANAGER("/manage/staff");

    private final String homePath;

    Role(String homePath) {
        this.homePath = homePath;
    }

    /** Where this role goes after logging in. */
    public String homePath() {
        return homePath;
    }
}
