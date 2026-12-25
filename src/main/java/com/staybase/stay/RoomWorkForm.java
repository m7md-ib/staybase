package com.staybase.stay;

import com.staybase.room.RoomLogEntry.Kind;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Finished work in a room. */
public class RoomWorkForm {

    @NotNull(message = "{form.required}")
    private Kind kind;

    @Size(max = 500, message = "{form.long}")
    private String note;

    public Kind getKind() {
        return kind;
    }

    public void setKind(Kind kind) {
        this.kind = kind;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note == null || note.isBlank() ? null : note.strip();
    }
}
