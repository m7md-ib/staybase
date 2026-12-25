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
import com.staybase.account.SignedInUser;
import com.staybase.hotel.HotelRepository;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** Who cleaned or repaired a room, and the reserved state and guest names on the board. */
class RoomLogIT extends HotelTestBase {

    @Autowired
    HotelRepository hotels;

    private LocalDate today;

    @BeforeEach
    void names() {
        today = hotels.get().today();
        jdbc.sql("INSERT INTO employee (user_id, first_name, last_name, hired_on) VALUES (?, 'Rami', 'Khoury', ?)")
                .params(reception.getId(), today)
                .update();
    }

    @Test
    void aRoomWithAnArrivalTodayIsReservedForItsGuest() throws Exception {
        board().andExpect(content().string(containsString("Available: 2")));
        String number = book(saraGuest, room101, today, 1);
        book(omarGuest, room102, today.plusDays(1), 1);
        board().andExpect(content().string(containsString("Available: 1")))
                .andExpect(content().string(containsString("Reserved: 1")))
                .andExpect(content().string(containsString("tag RESERVED")))
                .andExpect(content().string(containsString("Sara Haddad")))
                .andExpect(content().string(not(containsString("Omar Nasser"))));

        checkIn(number, room101).andExpect(redirectedUrl("/desk/bookings/" + number + "?arrived"));
        board().andExpect(content().string(containsString("Reserved: 0")))
                .andExpect(content().string(containsString("Occupied: 1")));
        as(reception, get("/desk/rooms/" + room101)).andExpect(content().string(containsString("Sara Haddad")));
        as(manager, get("/manage/rooms/" + room101 + "/log"))
                .andExpect(content().string(containsString("/manage/bookings/" + number)));
    }

    @Test
    void aLateGuestReservesTheRoomOnlyWhileBookedNightsRemain() throws Exception {
        String number = book(saraGuest, room101, today, 2);
        moveBack(number, 1);
        board().andExpect(content().string(containsString("Reserved: 1")));
        moveBack(number, 1);
        board().andExpect(content().string(containsString("Reserved: 0")));
    }

    @Test
    void cleaningShowsWhoAndIsRecordedOnce() throws Exception {
        setStatus(room101, "NEEDS_CLEANING");
        atOnce(Collections.<Callable<Integer>>nCopies(
                8,
                () -> as(reception, post("/desk/rooms/" + room101 + "/clean"))
                        .andReturn()
                        .getResponse()
                        .getStatus()));
        assertThat(roomStatus(room101)).isEqualTo("AVAILABLE");
        assertThat(count("room_log WHERE kind = 'CLEANED'")).isEqualTo(1);
        for (String page : List.of("/desk/rooms/" + room101, "/manage/rooms/" + room101 + "/log")) {
            as(page.startsWith("/desk") ? reception : manager, get(page))
                    .andExpect(content().string(containsString("Rami Khoury")))
                    .andExpect(content().string(containsString("Cleaned</b>")));
        }
        as(reception, get("/desk/rooms/" + room102))
                .andExpect(content().string(containsString("Nothing is recorded yet")));
    }

    @Test
    void finishedWorkIsRecordedByHand() throws Exception {
        setStatus(room101, "NEEDS_CLEANING");
        setStatus(room102, "OCCUPIED");
        work(reception, room101, "CLEANED", "").andExpect(redirectedUrl("/desk/rooms/" + room101 + "?saved"));
        assertThat(roomStatus(room101)).isEqualTo("AVAILABLE");
        work(reception, room102, "CLEANED", "Towels");
        work(manager, room102, "REPAIRED", "Fixed the <b>tap</b>")
                .andExpect(redirectedUrl("/manage/rooms/" + room102 + "/log?saved"));
        assertThat(roomStatus(room102)).isEqualTo("OCCUPIED");
        as(reception, get("/desk/rooms/" + room102))
                .andExpect(content().string(containsString("Fixed the &lt;b&gt;tap&lt;/b&gt;")))
                .andExpect(content().string(containsString("boss@example.com")));

        work(reception, room101, "REPAIRED", " ")
                .andExpect(content().string(containsString("Write what was repaired")));
        for (String kind : List.of("", "OUT_OF_SERVICE", "RETURNED")) {
            work(reception, room101, kind, "x").andExpect(content().string(containsString("This field is required")));
        }
        assertThat(count("room_log")).isEqualTo(3);
        assertThat(roomStatus(room101)).isEqualTo("AVAILABLE");
        work(reception, 0, "CLEANED", "").andExpect(status().isNotFound());
    }

    @Test
    void takingARoomOutOfServiceNeedsAReason() throws Exception {
        outOfService(room101, true, " ").andExpect(content().string(containsString("This field is required")));
        assertThat(roomStatus(room101)).isEqualTo("AVAILABLE");
        String page = "/manage/rooms/" + room101 + "/log?saved";
        outOfService(room101, true, "Air conditioner is broken").andExpect(redirectedUrl(page));
        outOfService(room101, true, "Again").andExpect(redirectedUrl(page));
        board().andExpect(content().string(containsString("Out of service: 1")));
        as(reception, get("/desk/rooms/" + room101))
                .andExpect(content().string(containsString("Air conditioner is broken")));

        outOfService(room101, false, "").andExpect(redirectedUrl(page));
        assertThat(roomStatus(room101)).isEqualTo("AVAILABLE");
        assertThat(count("room_log")).isEqualTo(2);
    }

    @Test
    void onlyAnOutOfServiceRoomReturnsAndAnOccupiedOneStays() throws Exception {
        setStatus(room101, "NEEDS_CLEANING");
        outOfService(room101, false, "");
        assertThat(roomStatus(room101)).isEqualTo("NEEDS_CLEANING");
        setStatus(room101, "OCCUPIED");
        outOfService(room101, true, "Broken lock")
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("The room is occupied")));
        assertThat(roomStatus(room101)).isEqualTo("OCCUPIED");
        assertThat(count("room_log")).isZero();
    }

    @Test
    void onlyTheManagerTakesRoomsOutOfService() throws Exception {
        for (SignedInUser who : List.of(reception, sara)) {
            as(who, post("/manage/rooms/" + room101 + "/out-of-service").param("out", "true"))
                    .andExpect(status().isForbidden());
        }
        as(sara, get("/desk/rooms/" + room101)).andExpect(status().isForbidden());
        as(reception, get("/desk/rooms/" + room101)).andExpect(content().string(not(containsString("out-of-service"))));
    }

    @Test
    void theLanguageCanChangeAfterARefusedForm() throws Exception {
        as(manager, get("/manage/rooms/" + room101 + "/out-of-service"))
                .andExpect(redirectedUrl("/manage/rooms/" + room101 + "/log"));
        for (String form : List.of("tasks", "evaluations")) {
            as(manager, get("/manage/staff/" + reception.getId() + "/" + form))
                    .andExpect(redirectedUrl("/manage/staff/" + reception.getId()));
        }
    }

    private ResultActions board() throws Exception {
        return as(reception, get("/desk"));
    }

    private ResultActions work(SignedInUser who, long room, String kind, String note) throws Exception {
        String page = who == manager ? "/manage/rooms/" + room + "/log" : "/desk/rooms/" + room;
        return as(who, post(page).param("kind", kind).param("note", note));
    }

    private ResultActions outOfService(long room, boolean out, String reason) throws Exception {
        return as(
                manager,
                post("/manage/rooms/" + room + "/out-of-service")
                        .param("out", String.valueOf(out))
                        .param("reason", reason));
    }

    /** As if the booking had started a day earlier. */
    private void moveBack(String number, int days) {
        jdbc.sql("""
                        UPDATE reservation SET check_in_date = check_in_date - INTERVAL ? DAY,
                            check_out_date = check_out_date - INTERVAL ? DAY
                        WHERE booking_number = ?
                        """).params(days, days, number).update();
    }

    private void setStatus(long room, String status) {
        jdbc.sql("UPDATE room SET status = ? WHERE id = ?").params(status, room).update();
    }

    private String roomStatus(long room) {
        return jdbc.sql("SELECT status FROM room WHERE id = ?")
                .param(room)
                .query(String.class)
                .single();
    }
}
