package com.staybase.guest;

import com.staybase.shared.Choice;
import java.text.Collator;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** All countries by their two-letter ISO code, named by Java in the language of the page. */
final class Countries {

    private static final Set<String> CODES = Set.of(Locale.getISOCountries());

    private Countries() {}

    static boolean exists(String code) {
        return CODES.contains(code);
    }

    static List<Choice> choices(Locale language) {
        return Arrays.stream(Locale.getISOCountries())
                .map(code -> new Choice(code, Locale.of("", code).getDisplayCountry(language)))
                .sorted(Comparator.comparing(Choice::text, Collator.getInstance(language)))
                .toList();
    }
}
