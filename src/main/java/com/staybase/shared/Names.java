package com.staybase.shared;

import java.util.Locale;

/** What the hotel calls something, in both languages. */
public record Names(String en, String ar) {

    public String in(Locale locale) {
        return locale.getLanguage().equals("en") ? en : ar;
    }
}
