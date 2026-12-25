package com.staybase.stay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.staybase.HotelTestBase;
import com.staybase.hotel.HotelRepository;
import com.staybase.payment.PaymentService;
import com.staybase.reservation.DailyExpenses;
import com.staybase.reservation.DailyExpenses.Day;
import com.staybase.reservation.ReservationService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** What a stay costs, day by day. */
class ExpensesIT extends HotelTestBase {

    @Autowired
    ReservationService reservations;

    @Autowired
    PaymentService payments;

    @Autowired
    HotelRepository hotels;

    private LocalDate today;
    /** Sara's stay in room 101, two nights at 60.00. */
    private String number;

    @BeforeEach
    void saraIsInHerRoom() throws Exception {
        today = hotels.get().today();
        number = book(saraGuest, room101, today, 2);
        checkIn(number, room101);
    }

    @AfterEach
    void hotelTime() {
        jdbc.sql("UPDATE hotel SET time_zone = 'UTC'").update();
    }

    @Test
    void everyChargeIsOnItsDayAndTheTotalIsThatOfTheBill() throws Exception {
        order("3.33", 3);
        order("0", 1);
        activityOn(today.plusDays(2));

        DailyExpenses expenses = expenses();
        assertThat(expenses.days()).extracting(Day::date).containsExactly(today, today.plusDays(1), today.plusDays(2));
        assertThat(expenses.days())
                .extracting(day -> day.total().toPlainString())
                .containsExactly("69.99", "60.00", "24.00");
        assertThat(expenses.days().get(0).charges()).hasSize(1);
        assertThat(expenses.days().get(2).night()).isNull();
        assertThat(expenses.total())
                .isEqualByComparingTo(payments.ledger(number, sara).balance());

        as(sara, get("/bookings/" + number)).andExpect(content().string(containsString("/expenses\"")));
        as(sara, get("/bookings/" + number + "/expenses"))
                .andExpect(content().string(containsString("69.99 USD")))
                .andExpect(content().string(containsString("3 × 3.33 USD")));
        as(reception, get("/desk/bookings/" + number + "/expenses")).andExpect(status().isOk());
        as(manager, get("/manage/bookings/" + number + "/expenses")).andExpect(status().isOk());
    }

    @Test
    void anOrderCountsOnTheHotelDayItWasSent() throws Exception {
        order("5", 1);
        jdbc.sql("UPDATE hotel SET time_zone = 'Asia/Amman'").update();
        // 22:30 UTC is already the next day in Amman.
        jdbc.sql("UPDATE service_request SET created_at = ?")
                .param(LocalDateTime.of(today, LocalTime.of(22, 30)))
                .update();
        assertThat(expenses().days())
                .extracting(day -> day.total().toPlainString())
                .containsExactly("60.00", "65.00");
    }

    @Test
    void onlyForStaysThatBeganAndOnlyForTheirPeople() throws Exception {
        as(omar, get("/bookings/" + number + "/expenses")).andExpect(status().isNotFound());
        as(sara, get("/desk/bookings/" + number + "/expenses")).andExpect(status().isForbidden());
        String later = book(omarGuest, room102, today.plusDays(1), 1);
        as(omar, get("/bookings/" + later + "/expenses")).andExpect(redirectedUrl("/bookings/" + later));
    }

    private DailyExpenses expenses() {
        return reservations.expenses(reservations.details(number, sara));
    }

    private void order(String price, int quantity) throws Exception {
        jdbc.sql("INSERT INTO service_item (category, name_en, name_ar, price) VALUES ('FOOD', 'Tea', 'شاي', ?)")
                .param(price)
                .update();
        as(
                        sara,
                        post("/bookings/" + number + "/services")
                                .param("key", UUID.randomUUID().toString())
                                .param("quantities[" + lastId("service_item") + "]", String.valueOf(quantity)))
                .andExpect(redirectedUrl("/bookings/" + number + "/services?sent"));
    }

    private void activityOn(LocalDate day) throws Exception {
        jdbc.sql("INSERT INTO activity (kind, name_en, name_ar, price) VALUES ('TOUR', 'Tour', 'جولة', 12)")
                .update();
        jdbc.sql("""
                        INSERT INTO activity_session (activity_id, starts_at, ends_at, capacity)
                        SELECT MAX(id), ?, ?, 5 FROM activity
                        """).params(day.atTime(9, 0), day.atTime(10, 0)).update();
        as(
                        sara,
                        post("/bookings/" + number + "/activities")
                                .param("sessionId", String.valueOf(lastId("activity_session")))
                                .param("people", "2")
                                .param("key", UUID.randomUUID().toString()))
                .andExpect(redirectedUrl("/bookings/" + number + "/activities?booked"));
    }
}
