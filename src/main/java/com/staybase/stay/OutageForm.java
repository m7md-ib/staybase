package com.staybase.stay;

import jakarta.validation.constraints.Size;

/** Takes a room out of service, or returns it. */
public class OutageForm {

    private boolean out;

    @Size(max = 500, message = "{form.long}")
    private String reason;

    public boolean isOut() {
        return out;
    }

    public void setOut(boolean out) {
        this.out = out;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason == null || reason.isBlank() ? null : reason.strip();
    }
}
