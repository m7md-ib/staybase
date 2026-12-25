package com.staybase.report;

import com.staybase.shared.Names;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Where the sales come from, who stayed, and what employees did. Sales are what guests are charged for the period,
 * before tax. They differ from the money received, which can come before or after the stay.
 *
 * @param arrivals stays that began
 * @param guests people in those stays
 * @param rating average of the reviews written, null when there are none
 */
public record Breakdown(
        List<RoomSales> rooms,
        List<Sold> sold,
        int arrivals,
        int guests,
        List<Country> countries,
        BigDecimal rating,
        int reviews,
        List<Work> work) {

    private static final int BEST = 10;

    public enum Source {
        ROOMS,
        FOOD,
        SERVICES,
        ACTIVITIES
    }

    /** One type of room. */
    public record RoomSales(Names type, int nights, BigDecimal sales) {

        public BigDecimal average() {
            return sales.divide(BigDecimal.valueOf(nights), sales.scale(), RoundingMode.HALF_UP);
        }
    }

    /** One item or activity; {@code quantity} counts people for activities. */
    public record Sold(Source source, Names names, int quantity, BigDecimal sales) {}

    /** @param code two-letter ISO code, or null when the guest gave none */
    public record Country(String code, int stays) {

        public String name(Locale language) {
            return Locale.of("", code).getDisplayCountry(language);
        }
    }

    /** One employee; {@code rating} is null without an evaluation in the period. */
    public record Work(String name, BigDecimal shiftHours, int tasksDone, BigDecimal rating) {}

    /** @param percent of all sales, with one decimal */
    public record Share(Source source, BigDecimal sales, BigDecimal percent) {}

    public BigDecimal sales() {
        return Stream.of(Source.values()).map(this::sales).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** All four sources, or nothing when nothing was sold. */
    public List<Share> shares() {
        BigDecimal all = sales();
        if (all.signum() == 0) {
            return List.of();
        }
        return Stream.of(Source.values())
                .map(source -> new Share(
                        source,
                        sales(source),
                        sales(source).multiply(BigDecimal.valueOf(100)).divide(all, 1, RoundingMode.HALF_UP)))
                .toList();
    }

    /** By what they brought in, then by how often they were ordered. */
    public List<Sold> best() {
        return sold.stream()
                .sorted(Comparator.comparing(Sold::sales)
                        .thenComparing(Sold::quantity)
                        .reversed())
                .limit(BEST)
                .toList();
    }

    private BigDecimal sales(Source source) {
        Stream<BigDecimal> amounts = source == Source.ROOMS
                ? rooms.stream().map(RoomSales::sales)
                : sold.stream().filter(item -> item.source() == source).map(Sold::sales);
        return amounts.reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
