package com.staybase.stay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.staybase.HotelTestBase;
import com.staybase.hotel.HotelRepository;
import com.staybase.room.RoomService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** F16 to F18: arrival, departure, invoice and cleaning. */
class StayIT extends HotelTestBase {

    @Autowired
    HotelRepository hotels;

    @Autowired
    RoomService rooms;

    private LocalDate today;

    @BeforeEach
    void date() {
        today = hotels.get().today();
    }

    @Test
    void aWholeStayFromArrivalToCleanRoom() throws Exception {
        String number = book(saraGuest, room101, today, 2);
        as(reception, get("/desk")).andExpect(content().string(containsString("Arrivals today (1)")));
        checkIn(number, room101).andExpect(redirectedUrl("/desk/bookings/" + number + "?arrived"));
        assertThat(statusOf(number)).isEqualTo("CHECKED_IN");
        assertThat(roomStatus(room101)).isEqualTo("OCCUPIED");
        as(reception, get("/desk"))
                .andExpect(content().string(containsString("Arrivals today (0)")))
                .andExpect(content().string(containsString("/desk/bookings/" + number)));

        as(reception, get("/desk/bookings/" + number + "/check-out"))
                .andExpect(content().string(containsString("still has to pay 132.00 USD")));
        checkOut(number).andExpect(redirectedUrl("/desk/bookings/" + number + "/check-out"));
        assertThat(statusOf(number)).isEqualTo("CHECKED_IN");
        assertThat(count("invoice")).isZero();

        pay(number, "131.99");
        checkOut(number).andExpect(redirectedUrl("/desk/bookings/" + number + "/check-out"));
        pay(number, "0.01");
        checkOut(number).andExpect(redirectedUrl("/desk/bookings/" + number + "/invoice?left"));
        assertThat(statusOf(number)).isEqualTo("CHECKED_OUT");
        assertThat(roomStatus(room101)).isEqualTo("NEEDS_CLEANING");
        as(reception, get("/desk/bookings/" + number + "/invoice"))
                .andExpect(content().string(containsString("INV-" + number)))
                .andExpect(content().string(containsString("2 × 60.00 USD")))
                .andExpect(content().string(containsString("12.00 USD")))
                .andExpect(content().string(containsString("132.00 USD")));

        as(reception, post("/desk/rooms/" + room101 + "/clean")).andExpect(redirectedUrl("/desk"));
        assertThat(roomStatus(room101)).isEqualTo("AVAILABLE");
    }

    @Test
    void idIsRequiredOnceAndStoredEncrypted() throws Exception {
        String number = book(saraGuest, room101, today, 1);
        String url = "/desk/bookings/" + number + "/check-in";
        String room = String.valueOf(room101);
        as(reception, post(url).param("roomId", room))
                .andExpect(content().string(containsString("Choose the type of ID")));
        as(reception, post(url).param("roomId", room).param("idType", "PASSPORT"))
                .andExpect(content().string(containsString("Enter the number")));
        as(
                        reception,
                        post(url)
                                .param("roomId", room)
                                .param("idType", "PASSPORT")
                                .param("idNumber", "a!"))
                .andExpect(content().string(containsString("4 to 30")));
        assertThat(statusOf(number)).isEqualTo("CONFIRMED");
        assertThat(roomStatus(room101)).isEqualTo("AVAILABLE");
        checkIn(number, room101);
        assertThat(count("guest WHERE id_type = 'PASSPORT' AND LOCATE('AB123456', id_number_cipher) = 0"))
                .isEqualTo(1);

        String next = book(saraGuest, room102, today, 1);
        as(reception, get("/desk/bookings/" + next + "/check-in"))
                .andExpect(content().string(containsString("ends in 456")))
                .andExpect(content().string(not(containsString("AB123456"))));
        as(reception, post("/desk/bookings/" + next + "/check-in").param("roomId", String.valueOf(room102)))
                .andExpect(redirectedUrl("/desk/bookings/" + next + "?arrived"));
    }

    @Test
    void arrivalOnlyDuringTheBookedNights() throws Exception {
        String early = book(saraGuest, room101, today.plusDays(1), 1);
        as(reception, get("/desk/bookings/" + early + "/check-in")).andExpect(redirectedUrl("/desk/bookings/" + early));
        checkIn(early, room101).andExpect(content().string(containsString("Check-in is possible from")));
        assertThat(statusOf(early)).isEqualTo("CONFIRMED");

        String missed = book(omarGuest, room102, today, 1);
        moveBack(missed, 1);
        checkIn(missed, room102).andExpect(content().string(containsString("Check-in is possible from")));

        long other = room("103");
        String late = book(omarGuest, other, today, 2);
        moveBack(late, 1);
        checkIn(late, other).andExpect(status().is3xxRedirection());
        assertThat(statusOf(late)).isEqualTo("CHECKED_IN");
    }

    @Test
    void cancelledBookingCannotArriveOrLeave() throws Exception {
        String number = book(saraGuest, room101, today, 1);
        checkOut(number);
        assertThat(statusOf(number)).isEqualTo("CONFIRMED");
        as(reception, post("/desk/bookings/" + number + "/cancel"));
        checkIn(number, room101);
        checkOut(number);
        assertThat(statusOf(number)).isEqualTo("CANCELLED");
        assertThat(roomStatus(room101)).isEqualTo("AVAILABLE");
        assertThat(count("invoice")).isZero();
    }

    @Test
    void anotherReadyRoomKeepsTheBookedPrice() throws Exception {
        String number = book(saraGuest, room101, today, 2);
        jdbc.sql("UPDATE room SET status = 'NEEDS_CLEANING' WHERE id = ?")
                .param(room101)
                .update();
        jdbc.sql("UPDATE room SET price_per_night = 500 WHERE id = ?")
                .param(room102)
                .update();
        as(reception, get("/desk/bookings/" + number + "/check-in"))
                .andExpect(content().string(containsString("Room 101 is not ready")));
        checkIn(number, room101).andExpect(content().string(containsString("This room is not ready")));
        checkIn(number, room102).andExpect(redirectedUrl("/desk/bookings/" + number + "?arrived"));
        assertThat(roomStatus(room102)).isEqualTo("OCCUPIED");
        assertThat(roomStatus(room101)).isEqualTo("NEEDS_CLEANING");
        assertThat(count("reservation_night WHERE price = 60 AND room_id = " + room102))
                .isEqualTo(2);
        tryToBook(omarGuest, room102, today, 1).andExpect(content().string(containsString("no longer free")));
        book(omarGuest, room101, today, 2);
    }

    @Test
    void aRoomPromisedToOthersOrTooSmallIsRefused() throws Exception {
        String number = book(saraGuest, room101, today, 2);
        book(omarGuest, room102, today.plusDays(1), 1);
        checkIn(number, room102).andExpect(content().string(containsString("no longer free")));
        long small = room("103");
        jdbc.sql("UPDATE room SET capacity = 1 WHERE id = ?").param(small).update();
        checkIn(number, small).andExpect(content().string(containsString("more guests than")));
        assertThat(statusOf(number)).isEqualTo("CONFIRMED");
        assertThat(count("reservation_night WHERE room_id = " + room101)).isEqualTo(2);
    }

    @Test
    void leavingEarlyChargesAllNightsAndFreesTheRest() throws Exception {
        String number = book(saraGuest, room101, today, 3);
        moveBack(number, 1);
        checkIn(number, room101);
        as(reception, get("/desk/bookings/" + number + "/check-out"))
                .andExpect(content().string(containsString("leaving early")));
        pay(number, "198");
        checkOut(number);
        assertThat(jdbc.sql("SELECT total FROM invoice").query(BigDecimal.class).single())
                .isEqualByComparingTo("198");
        assertThat(count("reservation_night WHERE blocks_room = 1")).isEqualTo(1);
        book(omarGuest, room101, today, 2);
    }

    @Test
    void invoiceStaysAsIssued() throws Exception {
        String number = book(saraGuest, room101, today, 3);
        jdbc.sql("UPDATE reservation_night SET price = 90 WHERE stay_date = ?")
                .param(today.plusDays(2))
                .update();
        checkIn(number, room101);
        pay(number, "231");
        checkOut(number);
        assertThat(count("invoice_line")).isEqualTo(2);
        jdbc.sql("UPDATE room SET price_per_night = 999, room_number = '999' WHERE id = ?")
                .param(room101)
                .update();
        as(sara, get("/bookings/" + number + "/invoice"))
                .andExpect(content().string(containsString("101, " + today + " – " + today.plusDays(1))))
                .andExpect(content().string(containsString("1 × 90.00 USD")))
                .andExpect(content().string(containsString("231.00 USD")));
    }

    @Test
    void noShowFreesTheRoomOnlyAfterTheArrivalDay() throws Exception {
        String number = book(saraGuest, room101, today, 3);
        as(reception, post("/desk/bookings/" + number + "/no-show"))
                .andExpect(redirectedUrl("/desk/bookings/" + number));
        assertThat(statusOf(number)).isEqualTo("CONFIRMED");
        pay(number, "198");
        moveBack(number, 1);
        as(reception, get("/desk/bookings/" + number))
                .andExpect(content().string(containsString("Did the guest not come?")));
        as(reception, get("/desk")).andExpect(content().string(containsString("Late since")));
        as(reception, post("/desk/bookings/" + number + "/no-show"))
                .andExpect(redirectedUrl("/desk/bookings/" + number + "?noshow"));
        assertThat(statusOf(number)).isEqualTo("NO_SHOW");
        assertThat(count("payment WHERE kind = 'REFUND'")).isZero();
        as(reception, get("/desk/bookings/" + number))
                .andExpect(content().string(not(containsString("Give the guest back"))));
        book(omarGuest, room101, today, 2);
        checkIn(number, room101);
        assertThat(statusOf(number)).isEqualTo("NO_SHOW");
    }

    @Test
    void eachRoleSeesOnlyWhatItMay() throws Exception {
        String number = book(saraGuest, room101, today, 1);
        as(sara, get("/bookings/" + number + "/invoice")).andExpect(status().isNotFound());
        for (var who : List.of(sara, manager)) {
            for (String step : List.of("check-in", "check-out", "no-show")) {
                as(who, post("/desk/bookings/" + number + "/" + step)).andExpect(status().isForbidden());
            }
            as(who, post("/desk/rooms/" + room101 + "/clean")).andExpect(status().isForbidden());
        }
        checkIn(number, room101);
        as(manager, get("/manage/bookings/" + number)).andExpect(content().string(not(containsString("check-out\""))));
        pay(number, "66");
        checkOut(number);
        as(sara, get("/bookings/" + number + "/invoice")).andExpect(status().isOk());
        as(manager, get("/manage/bookings/" + number + "/invoice")).andExpect(status().isOk());
        as(omar, get("/bookings/" + number + "/invoice")).andExpect(status().isNotFound());
    }

    @Test
    void onlyARoomThatNeedsCleaningBecomesAvailable() throws Exception {
        String number = book(saraGuest, room101, today, 1);
        checkIn(number, room101);
        as(reception, post("/desk/rooms/" + room101 + "/clean"));
        assertThat(roomStatus(room101)).isEqualTo("OCCUPIED");
        jdbc.sql("UPDATE room SET status = 'OUT_OF_SERVICE' WHERE id = ?")
                .param(room102)
                .update();
        as(reception, post("/desk/rooms/" + room102 + "/clean"));
        assertThat(roomStatus(room102)).isEqualTo("OUT_OF_SERVICE");
        as(reception, post("/desk/rooms/0/clean")).andExpect(status().isNotFound());
    }

    @Test
    void manyCheckOutsAtOnceGiveOneInvoice() throws Exception {
        String number = book(saraGuest, room101, today, 1);
        checkIn(number, room101);
        pay(number, "66");
        List<Integer> answers = atOnce(Collections.<Callable<Integer>>nCopies(
                10, () -> checkOut(number).andReturn().getResponse().getStatus()));
        assertThat(answers).containsOnly(302);
        assertThat(count("invoice")).isEqualTo(1);
        assertThat(statusOf(number)).isEqualTo("CHECKED_OUT");
    }

    @Test
    void twoGuestsCannotEnterTheSameRoomAtOnce() throws Exception {
        String first = book(saraGuest, room101, today, 1);
        String second = book(omarGuest, room102, today, 1);
        long free = room("103");
        atOnce(List.<Callable<Integer>>of(
                () -> checkIn(first, free).andReturn().getResponse().getStatus(),
                () -> checkIn(second, free).andReturn().getResponse().getStatus()));
        assertThat(count("reservation WHERE status = 'CHECKED_IN'")).isEqualTo(1);
        assertThat(count("reservation_night WHERE blocks_room = 1 AND room_id = " + free))
                .isEqualTo(1);
    }

    @Test
    void arrivalAndOutOfServiceAtOnceNeverBothHappen() throws Exception {
        String number = book(saraGuest, room101, today, 1);
        atOnce(List.<Callable<Boolean>>of(
                () -> checkIn(number, room101).andReturn().getResponse().getStatus() == 302,
                () -> rooms.setOutOfService(room101, true)));
        boolean arrived = statusOf(number).equals("CHECKED_IN");
        assertThat(roomStatus(room101)).isEqualTo(arrived ? "OCCUPIED" : "OUT_OF_SERVICE");
    }

    private ResultActions checkIn(String number, long room) throws Exception {
        return as(
                reception,
                post("/desk/bookings/" + number + "/check-in")
                        .param("roomId", String.valueOf(room))
                        .param("idType", "PASSPORT")
                        .param("idNumber", "ab 123456"));
    }

    private ResultActions checkOut(String number) throws Exception {
        return as(reception, post("/desk/bookings/" + number + "/check-out"));
    }

    private void pay(String number, String amount) throws Exception {
        as(
                        reception,
                        post("/desk/bookings/" + number + "/pay")
                                .param("amount", amount)
                                .param("method", "CASH")
                                .param("key", UUID.randomUUID().toString()))
                .andExpect(redirectedUrl("/desk/bookings/" + number + "?recorded"));
    }

    /** As if the booking had started some days ago. Dates in the past cannot be booked. */
    private void moveBack(String number, int days) {
        jdbc.sql("""
                        UPDATE reservation SET check_in_date = check_in_date - INTERVAL ? DAY,
                            check_out_date = check_out_date - INTERVAL ? DAY
                        WHERE booking_number = ?
                        """).params(days, days, number).update();
        jdbc.sql("""
                        UPDATE reservation_night SET stay_date = stay_date - INTERVAL ? DAY
                        WHERE reservation_id = (SELECT id FROM reservation WHERE booking_number = ?)
                        ORDER BY stay_date
                        """).params(days, number).update();
    }

    private String roomStatus(long room) {
        return jdbc.sql("SELECT status FROM room WHERE id = ?")
                .param(room)
                .query(String.class)
                .single();
    }
}
