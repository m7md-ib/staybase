package com.staybase.room;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.util.Locale;

@Entity
public class RoomType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nameEn;
    private String nameAr;

    /** Fill with {@link #rename} before saving. */
    RoomType() {}

    public void rename(String newNameEn, String newNameAr) {
        nameEn = newNameEn;
        nameAr = newNameAr;
    }

    public String name(Locale locale) {
        return locale.getLanguage().equals("en") ? nameEn : nameAr;
    }

    public Long getId() {
        return id;
    }

    public String getNameEn() {
        return nameEn;
    }

    public String getNameAr() {
        return nameAr;
    }
}
