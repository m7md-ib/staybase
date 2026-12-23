package com.staybase.account;

/** The email or phone already belongs to an account. */
public class ContactTakenException extends RuntimeException {

    private final String field;

    public ContactTakenException(String field) {
        super("Contact detail already in use: " + field);
        this.field = field;
    }

    /** Name of the form field to correct. */
    public String field() {
        return field;
    }
}
