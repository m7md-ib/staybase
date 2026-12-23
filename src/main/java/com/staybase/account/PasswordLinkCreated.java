package com.staybase.account;

/** Contains the secret link token: never log it. */
record PasswordLinkCreated(Long userId, String email, String language, String token, boolean invitation) {

    @Override
    public String toString() {
        return "PasswordLinkCreated[userId=" + userId + "]";
    }
}
