package com.staybase.room;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class RoomTypeForm {

    @NotBlank(message = "{form.required}")
    @Size(max = 60, message = "{form.long}")
    private String nameAr;

    @NotBlank(message = "{form.required}")
    @Size(max = 60, message = "{form.long}")
    private String nameEn;

    public static RoomTypeForm of(RoomType type) {
        var form = new RoomTypeForm();
        form.nameAr = type.getNameAr();
        form.nameEn = type.getNameEn();
        return form;
    }

    public String getNameAr() {
        return nameAr;
    }

    public void setNameAr(String nameAr) {
        this.nameAr = nameAr == null ? null : nameAr.strip();
    }

    public String getNameEn() {
        return nameEn;
    }

    public void setNameEn(String nameEn) {
        this.nameEn = nameEn == null ? null : nameEn.strip();
    }
}
