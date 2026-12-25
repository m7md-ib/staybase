package com.staybase.shared;

import java.util.Locale;

/** What the hotel calls something, in both languages. */
public record Names(String en, String ar) {

    /** For optional texts: the other language is better than nothing. */
    public String inAny(Locale locale) {
        String wanted = in(locale);
        return wanted != null ? wanted : en != null ? en : ar;
    }

    public String in(Locale locale) {
        return locale.getLanguage().equals("en") ? en : ar;
    }
}
