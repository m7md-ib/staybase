package com.staybase.room;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class StayPriceTest {

    private static final LocalDate JUNE_29 = LocalDate.of(2027, 6, 29);

    @Test
    void onlyNightsInsideTheSeasonChangePrice() {
        // Season: 30 June and 1 July. Stay: nights of 29 June to 2 July, leaving on 3 July.
        SeasonalRate season = season("2027-06-30", "2027-07-01", "20");
        StayPrice price = price("50", List.of(season), 4, "0.10", 2);
        assertThat(price.nights().stream().map(night -> night.price().toPlainString()))
                .containsExactly("50.00", "60.00", "60.00", "50.00");
        assertThat(price.nights().stream().map(StayPrice.Night::season)).containsExactly(null, "S", "S", null);
        assertThat(price.subtotal()).isEqualByComparingTo("220");
        assertThat(price.tax()).isEqualByComparingTo("22");
        assertThat(price.total()).isEqualByComparingTo("242");
    }

    @Test
    void checkOutDayIsNotCharged() {
        SeasonalRate startsOnCheckOutDay = season("2027-06-30", "2027-07-30", "100");
        assertThat(price("50", List.of(startsOnCheckOutDay), 1, "0", 2).total()).isEqualByComparingTo("50");
    }

    @Test
    void discountLowersThePrice() {
        assertThat(price("50", List.of(season("2027-06-01", "2027-06-30", "-12.5")), 1, "0", 2)
                        .total())
                .isEqualByComparingTo("43.75");
    }

    @Test
    void amountsAreRoundedToTheCurrencyAndStillAddUp() {
        // 33.335 x 1.1 = 36.6685 a night
        List<SeasonalRate> seasons = List.of(season("2027-06-01", "2027-07-30", "10"));
        StayPrice twoDecimals = price("33.335", seasons, 3, "0.16", 2);
        assertThat(twoDecimals.subtotal()).isEqualByComparingTo("110.01");
        assertThat(twoDecimals.tax()).isEqualByComparingTo("17.60");
        assertThat(twoDecimals.total()).isEqualByComparingTo("127.61");

        StayPrice threeDecimals = price("33.335", seasons, 3, "0.16", 3);
        assertThat(threeDecimals.subtotal()).isEqualByComparingTo("110.007");
        assertThat(threeDecimals.tax()).isEqualByComparingTo("17.601");
        assertThat(threeDecimals.total()).isEqualByComparingTo("127.608");
    }

    @Test
    void changePercentIsShownAsItWasEntered() {
        for (String percent : List.of("20", "-10", "12.5", "0", "100")) {
            assertThat(season("2027-06-01", "2027-06-02", percent)
                            .getChangePercent()
                            .toPlainString())
                    .isEqualTo(percent);
        }
    }

    private static SeasonalRate season(String first, String last, String percent) {
        var season = new SeasonalRate();
        season.update(null, "S", LocalDate.parse(first), LocalDate.parse(last), new BigDecimal(percent));
        return season;
    }

    private static StayPrice price(String base, List<SeasonalRate> seasons, int nights, String tax, int digits) {
        return StayPrice.calculate(
                new BigDecimal(base), seasons, JUNE_29, JUNE_29.plusDays(nights), new BigDecimal(tax), digits);
    }
}
