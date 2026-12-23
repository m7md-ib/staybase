package com.staybase.hotel;

import com.staybase.shared.RuleException;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Currency;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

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

    /**
     * Stored prices and payments are plain numbers in the hotel's currency, so it is fixed from the first
     * booking on. A new tax rate is for new bookings: each booking keeps its own.
     */
    @Transactional
    public void save(HotelForm form) {
        boolean booked = jdbc.sql("SELECT EXISTS (SELECT 1 FROM reservation)")
                .query(Boolean.class)
                .single();
        if (booked && !get().currency().getCurrencyCode().equals(form.getCurrency())) {
            throw new RuleException("currency", "hotel.currency.fixed");
        }
        jdbc.sql("""
                        INSERT INTO hotel (id, name, location, stars, email, phone, currency, tax_rate, time_zone,
                                           check_in_time, check_out_time)
                        VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) AS new
                        ON DUPLICATE KEY UPDATE name = new.name, location = new.location, stars = new.stars,
                            email = new.email, phone = new.phone, currency = new.currency, tax_rate = new.tax_rate,
                            time_zone = new.time_zone, check_in_time = new.check_in_time,
                            check_out_time = new.check_out_time
                        """)
                .params(
                        form.getName(),
                        form.getLocation(),
                        form.getStars(),
                        form.getEmail(),
                        form.getPhone(),
                        form.getCurrency(),
                        form.getTaxPercent().movePointLeft(2),
                        form.getTimeZone(),
                        form.getCheckInTime(),
                        form.getCheckOutTime())
                .update();
    }

    public Hotel get() {
        return find().orElseThrow(HotelNotSetUpException::new);
    }
}
