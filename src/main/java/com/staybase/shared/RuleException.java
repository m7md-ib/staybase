package com.staybase.shared;

/** A rule refused the input. The form shows the message next to the field. */
public class RuleException extends RuntimeException {

    private final String field;

    public RuleException(String field, String messageKey) {
        super(messageKey);
        this.field = field;
    }

    public String field() {
        return field;
    }

    public String messageKey() {
        return getMessage();
    }
}
