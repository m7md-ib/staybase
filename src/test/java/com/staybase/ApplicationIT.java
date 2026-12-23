package com.staybase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Runs against a real MySQL database, given by the STAYBASE_DB_* variables. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@Transactional
class ApplicationIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Test
    void homePageShowsHotelFromDatabase() throws Exception {
        jdbc.sql("UPDATE hotel SET name = 'Test Hotel'").update();
        mvc.perform(get("/").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Welcome to Test Hotel")))
                .andExpect(content().string(containsString("14:00")));
    }

    @Test
    void homePageWorksBeforeHotelIsSetUp() throws Exception {
        jdbc.sql("DELETE FROM hotel").update();
        mvc.perform(get("/").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("have not been set up yet")));
    }

    @Test
    void databaseRejectsSecondBookingOfTheSameNight() {
        addReservation(1, "2030-01-10");
        addReservation(2, "2030-01-10");
        addNight(1, "2030-01-10");
        assertThatThrownBy(() -> addNight(2, "2030-01-10")).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void cancelledNightCanBeBookedAgain() {
        addReservation(1, "2030-01-10");
        addReservation(2, "2030-01-10");
        addNight(1, "2030-01-10");
        jdbc.sql("UPDATE reservation_night SET blocks_room = NULL WHERE reservation_id = 1")
                .update();
        addNight(2, "2030-01-10");
        assertThat(jdbc.sql("SELECT COUNT(*) FROM reservation_night")
                        .query(Integer.class)
                        .single())
                .isEqualTo(2);
    }

    @Test
    void databaseRejectsCheckOutOnTheCheckInDay() {
        addReservation(1, "2030-01-10");
        assertThatThrownBy(() -> jdbc.sql("UPDATE reservation SET check_out_date = check_in_date")
                        .update())
                .hasMessageContaining("ck_reservation_dates");
    }

    private void addReservation(int id, String checkIn) {
        jdbc.sql("INSERT IGNORE INTO app_user (id, email, phone, password_hash, role)"
                        + " VALUES (1, 'test@example.com', '1', 'x', 'RECEPTIONIST')")
                .update();
        jdbc.sql("INSERT IGNORE INTO guest (id, full_name, email, phone)"
                        + " VALUES (1, 'Test Guest', 'guest@example.com', '2')")
                .update();
        jdbc.sql("INSERT IGNORE INTO room_type (id, name_en, name_ar) VALUES (1, 'Test', 'اختبار')")
                .update();
        jdbc.sql("INSERT IGNORE INTO room (id, room_number, room_type_id, floor, capacity, price_per_night)"
                        + " VALUES (1, 'T1', 1, 1, 2, 40)")
                .update();
        jdbc.sql("INSERT INTO reservation (id, booking_number, guest_id, room_id, created_by_user_id,"
                        + " check_in_date, check_out_date, guest_count, status, tax_rate)"
                        + " VALUES (:id, :number, 1, 1, 1, :checkIn, DATE_ADD(:checkIn, INTERVAL 1 DAY), 2,"
                        + " 'CONFIRMED', 0.1)")
                .param("id", id)
                .param("number", "TEST" + id)
                .param("checkIn", checkIn)
                .update();
    }

    private void addNight(int reservationId, String date) {
        jdbc.sql("INSERT INTO reservation_night (reservation_id, stay_date, room_id, price) VALUES (?, ?, 1, 40)")
                .params(reservationId, date)
                .update();
    }
}
