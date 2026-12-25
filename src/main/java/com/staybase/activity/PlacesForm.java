package com.staybase.activity;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;

/** Books places in one session. */
public class PlacesForm {

    @NotNull(message = "{activity.choose}")
    private Long sessionId;

    @NotNull(message = "{form.required}")
    @Min(value = 1, message = "{activity.people.min}")
    private Integer people = 1;

    @NotNull
    @Pattern(regexp = "[0-9a-f-]{36}")
    private String key;

    static PlacesForm empty() {
        var form = new PlacesForm();
        form.key = UUID.randomUUID().toString();
        return form;
    }

    public Long getSessionId() {
        return sessionId;
    }

    public void setSessionId(Long sessionId) {
        this.sessionId = sessionId;
    }

    public Integer getPeople() {
        return people;
    }

    public void setPeople(Integer people) {
        this.people = people;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }
}
