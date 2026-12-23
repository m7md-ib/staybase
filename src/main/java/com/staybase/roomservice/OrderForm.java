package com.staybase.roomservice;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class OrderForm {

    /** How many of each item, by its id. Empty means none. */
    private Map<Long, Integer> quantities = new HashMap<>();

    @Size(max = 500, message = "{form.long}")
    private String note;

    @NotNull
    @Pattern(regexp = "[0-9a-f-]{36}")
    private String key;

    static OrderForm empty() {
        var form = new OrderForm();
        form.key = UUID.randomUUID().toString();
        return form;
    }

    public Map<Long, Integer> getQuantities() {
        return quantities;
    }

    public void setQuantities(Map<Long, Integer> quantities) {
        this.quantities = quantities;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note == null || note.isBlank() ? null : note.strip();
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }
}
