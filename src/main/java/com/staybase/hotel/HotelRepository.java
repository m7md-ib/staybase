package com.staybase.hotel;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Currency;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class HotelRepository {

    private final JdbcClient jdbc;

    public HotelRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Empty until the hotel settings row has been created. */
    public Optional<Hotel> find() {
        return jdbc.sql(
                        "SELECT name, location, stars, email, phone, check_in_time, check_out_time, currency, tax_rate, time_zone"
                                + " FROM hotel")
                .query((row, index) -> new Hotel(
                        row.getString("name"),
                        row.getString("location"),
                        row.getInt("stars"),
                        row.getString("email"),
                        row.getString("phone"),
                        row.getObject("check_in_time", LocalTime.class),
                        row.getObject("check_out_time", LocalTime.class),
                        Currency.getInstance(row.getString("currency")),
                        row.getBigDecimal("tax_rate"),
                        ZoneId.of(row.getString("time_zone"))))
                .optional();
    }

    public Hotel get() {
        return find().orElseThrow(HotelNotSetUpException::new);
    }
}
