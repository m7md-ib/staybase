package com.staybase.account;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** One stored form for each email and phone, so the same person is always found. */
public final class ContactDetails {

    private static final Pattern PHONE = Pattern.compile("\\+[1-9][0-9]{7,14}");

    private ContactDetails() {}

    public static String email(String input) {
        return input == null ? "" : input.strip().toLowerCase(Locale.ROOT);
    }

    /** Accepts spaces, dashes, a leading 00 and Arabic digits; returns for example +15550100200. */
    public static String phone(String input) {
        if (input == null) {
            return "";
        }
        var digits = new StringBuilder();
        for (char c : Normalizer.normalize(input, Normalizer.Form.NFKC).toCharArray()) {
            if (Character.isDigit(c)) {
                digits.append(Character.getNumericValue(c));
            } else if (c == '+' || Character.isLetter(c)) {
                digits.append(c);
            }
        }
        String result = digits.toString();
        return result.startsWith("00") ? "+" + result.substring(2) : result;
    }

    public static boolean isValidPhone(String normalisedPhone) {
        return PHONE.matcher(normalisedPhone).matches();
    }
}
