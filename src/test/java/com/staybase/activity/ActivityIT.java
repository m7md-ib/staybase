package com.staybase.activity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.staybase.HotelTestBase;
import com.staybase.account.SignedInUser;
import com.staybase.hotel.HotelRepository;
import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** Gym, pool, spa and tours: places, the bill, and the manager's plan. */
class ActivityIT extends HotelTestBase {

    @Autowired
    HotelRepository hotels;

    private LocalDate today;
    private long tour;
    /** Tomorrow at 09:00, three places. */
    private long session;
    /** Sara's stay in room 101: two guests, two nights, 132.00 with tax. */
    private String number;

    @BeforeEach
    void saraIsInHerRoomAndThereIsATour() throws Exception {
        today = hotels.get().today();
        jdbc.sql("DELETE FROM activity_session").update();
        jdbc.sql("DELETE FROM activity").update();
        jdbc.sql(
                        "INSERT INTO activity (kind, name_en, name_ar, price) VALUES ('TOUR', 'Old town', 'البلدة القديمة', 12)")
                .update();
        tour = lastId("activity");
        session = session(today.plusDays(1).atTime(9, 0), 3);
        number = book(saraGuest, room101, today, 2);
        checkIn(number, room101);
    }

    @Test
    void fromTheBookingToTheInvoice() throws Exception {
        as(sara, get("/bookings/" + number)).andExpect(content().string(containsString("/activities\"")));
        as(sara, get("/bookings/" + number + "/activities"))
                .andExpect(content().string(containsString("Old town")))
                .andExpect(content().string(containsString("Places left: 3")));
        book(sara, number, session, "2").andExpect(redirectedUrl("/bookings/" + number + "/activities?booked"));
        as(reception, get("/desk/activities").param("day", today.plusDays(1).toString()))
                .andExpect(content().string(containsString("2 of 3 places taken")))
                .andExpect(content().string(containsString("Sara Haddad")));
        as(sara, get("/bookings/" + number)).andExpect(content().string(containsString("2 × 12.00 USD")));

        pay(number, "158.40");
        as(reception, get("/desk/bookings/" + number + "/check-out"))
                .andExpect(content().string(containsString("Activities still to come: 1")));
        checkOut(number);
        assertThat(statusOf(number)).isEqualTo("CHECKED_IN");

        sessionBegan();
        jdbc.sql("UPDATE activity SET price = 99, name_en = 'New'").update();
        checkOut(number).andExpect(redirectedUrl("/desk/bookings/" + number + "/invoice?left"));
        as(sara, get("/bookings/" + number + "/invoice"))
                .andExpect(content().string(containsString("Activity")))
                .andExpect(content().string(containsString("2 × 12.00 USD")))
                .andExpect(content().string(containsString("158.40 USD")));
        assertThat(count("invoice_line WHERE kind = 'ACTIVITY'")).isEqualTo(1);
    }

    /** Ten stays want the three places at the same moment. */
    @Test
    void aSessionNeverTakesMorePeopleThanItsCapacity() throws Exception {
        var stays = new ArrayList<String>();
        for (int i = 0; i < 10; i++) {
            long room = room("2" + (10 + i));
            String stay = book(omarGuest, room, today, 2);
            checkIn(stay, room);
            stays.add(stay);
        }
        List<Integer> results = atOnce(stays.stream()
                .<Callable<Integer>>map(stay -> () -> book(reception, stay, session, "1")
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .toList());
        assertThat(results).filteredOn(status -> status == 302).hasSize(3);
        assertThat(jdbc.sql("SELECT SUM(people) FROM activity_booking WHERE status = 'BOOKED'")
                        .query(Integer.class)
                        .single())
                .isEqualTo(3);
        book(sara, number, session, "1").andExpect(content().string(containsString("Not enough places")));
        as(sara, get("/bookings/" + number + "/activities")).andExpect(content().string(containsString("Full")));
    }

    @Test
    void sendingTheSameFormTwiceBooksOnce() throws Exception {
        String key = UUID.randomUUID().toString();
        Callable<Integer> send = () -> as(
                        sara,
                        post("/bookings/" + number + "/activities")
                                .param("sessionId", String.valueOf(session))
                                .param("people", "1")
                                .param("key", key))
                .andReturn()
                .getResponse()
                .getStatus();
        assertThat(atOnce(Collections.nCopies(5, send))).containsOnly(302);
        assertThat(count("activity_booking")).isEqualTo(1);
    }

    @Test
    void aCancelledPlaceIsFreeAgainAndPaidBack() throws Exception {
        book(sara, number, session, "2");
        String page = as(sara, post("/bookings/" + number + "/pay"))
                .andReturn()
                .getResponse()
                .getRedirectedUrl();
        mvc.perform(post(URI.create(page)).param("card", "4242").with(csrf()));
        cancel(sara, number).andExpect(redirectedUrl("/bookings/" + number + "/activities?cancelled"));
        cancel(sara, number);
        assertThat(count("payment WHERE kind = 'REFUND' AND amount = 26.4")).isEqualTo(1);
        as(sara, get("/bookings/" + number + "/activities"))
                .andExpect(content().string(containsString("Places left: 3")));
        as(sara, get("/bookings/" + number)).andExpect(content().string(not(containsString("2 × 12.00"))));
    }

    @Test
    void guestsCancelUntilTwoHoursBeforeAndReceptionUntilTheStart() throws Exception {
        book(sara, number, session, "1");
        jdbc.sql("UPDATE activity_session SET starts_at = ?, ends_at = ?")
                .params(now().plusHours(1), now().plusHours(3))
                .update();
        cancel(sara, number).andExpect(redirectedUrl("/bookings/" + number + "/activities?late"));
        assertThat(count("activity_booking WHERE status = 'BOOKED'")).isEqualTo(1);
        cancel(reception, number).andExpect(redirectedUrl("/desk/bookings/" + number + "/activities?cancelled"));

        book(reception, number, session, "1");
        sessionBegan();
        cancel(reception, number).andExpect(redirectedUrl("/desk/bookings/" + number + "/activities?late"));
        assertThat(count("activity_booking WHERE status = 'BOOKED'")).isEqualTo(1);
    }

    @Test
    void whatCannotBeBookedIsRefused() throws Exception {
        book(sara, number, session, "3").andExpect(content().string(containsString("more than the guests")));
        book(sara, number, session, "2");
        book(sara, number, session, "1").andExpect(content().string(containsString("more than the guests")));
        book(sara, number, session, "0").andExpect(content().string(containsString("at least 1")));
        long afterLeaving = session(today.plusDays(3).atTime(9, 0), 5);
        long past = session(today.minusDays(1).atTime(9, 0), 5);
        long closed = session(today.plusDays(1).atTime(15, 0), 5);
        setOpen(closed, false).andExpect(redirectedUrl("/manage/services/activities/" + tour + "?saved"));
        for (long gone : new long[] {afterLeaving, past, closed, 0}) {
            book(sara, number, gone, "1").andExpect(content().string(containsString("no longer be booked")));
        }
        as(
                        sara,
                        post("/bookings/" + number + "/activities")
                                .param("people", "1")
                                .param("key", UUID.randomUUID().toString()))
                .andExpect(content().string(containsString("Choose a session")));
        assertThat(count("activity_booking")).isEqualTo(1);

        String later = book(omarGuest, room102, today, 2);
        as(omar, get("/bookings/" + later + "/activities")).andExpect(redirectedUrl("/bookings/" + later));
        book(omar, later, session, "1").andExpect(content().string(containsString("only during the stay")));
    }

    @Test
    void eachRoleDoesOnlyItsPart() throws Exception {
        book(sara, number, session, "1");
        as(omar, get("/bookings/" + number + "/activities")).andExpect(status().isNotFound());
        book(omar, number, session, "1").andExpect(status().isNotFound());
        cancel(omar, number).andExpect(status().isNotFound());
        String omars = book(omarGuest, room102, today, 1);
        checkIn(omars, room102);
        cancel(omar, omars).andExpect(status().isNotFound());
        as(sara, get("/desk/activities")).andExpect(status().isForbidden());
        for (SignedInUser other : List.of(sara, reception)) {
            as(other, get("/manage/services/activities")).andExpect(status().isForbidden());
            as(other, post("/manage/services/activities/" + tour + "/active").param("value", "false"))
                    .andExpect(status().isForbidden());
        }
        assertThat(count("activity_booking WHERE status = 'BOOKED'")).isEqualTo(1);
    }

    @Test
    void theManagerPlansSessionsForSeveralDays() throws Exception {
        LocalDate first = today.plusDays(5);
        plan(first, first.plusDays(2), "10:00", "11:00", "4")
                .andExpect(redirectedUrl("/manage/services/activities/" + tour + "?saved"));
        assertThat(count("activity_session")).isEqualTo(4);
        plan(first.minusDays(1), first, "10:00", "11:00", "4")
                .andExpect(content().string(containsString("Nothing was added")));
        plan(first, first, "11:00", "11:00", "4").andExpect(content().string(containsString("after the start")));
        plan(first, first.minusDays(1), "12:00", "13:00", "4")
                .andExpect(content().string(containsString("31 days.")));
        plan(first, first.plusDays(31), "12:00", "13:00", "4")
                .andExpect(content().string(containsString("Choose a day from")));
        plan(today.minusDays(1), first, "12:00", "13:00", "4")
                .andExpect(content().string(containsString("already passed")));
        plan(first, first, "12:00", "13:00", "0").andExpect(content().string(containsString("between 1 and 500")));
        assertThat(count("activity_session")).isEqualTo(4);
        as(manager, get("/manage/services/activities/" + tour + "/sessions"))
                .andExpect(redirectedUrl("/manage/services/activities/" + tour));
        as(manager, get("/manage/services/activities/0")).andExpect(status().isNotFound());
        setOpen(0, false).andExpect(status().isNotFound());
    }

    @Test
    void theManagerAddsAndSwitchesOffActivities() throws Exception {
        save("/manage/services/activities", "Pool", "0").andExpect(redirectedUrl("/manage/services/activities?saved"));
        as(manager, get("/manage/services/activities")).andExpect(content().string(containsString("Pool")));
        save("/manage/services/activities", " ", "1.555")
                .andExpect(content().string(containsString("This field is required")));
        save("/manage/services/activities/" + tour, "Town", "1.555")
                .andExpect(content().string(containsString("more decimals")));
        save("/manage/services/activities/" + tour, "Town walk", "10");
        as(sara, get("/bookings/" + number + "/activities"))
                .andExpect(content().string(containsString("Town walk")))
                .andExpect(content().string(containsString("10.00 USD")));
        as(manager, post("/manage/services/activities/" + tour + "/active").param("value", "false"));
        book(sara, number, session, "1").andExpect(content().string(containsString("no longer be booked")));
    }

    private ResultActions book(SignedInUser who, String stay, long sessionId, String people) throws Exception {
        return as(
                who,
                post(bookings(who) + stay + "/activities")
                        .param("sessionId", String.valueOf(sessionId))
                        .param("people", people)
                        .param("key", UUID.randomUUID().toString()));
    }

    /** The newest booking of places. */
    private ResultActions cancel(SignedInUser who, String stay) throws Exception {
        return as(who, post(bookings(who) + stay + "/activities/" + lastId("activity_booking") + "/cancel"));
    }

    private String bookings(SignedInUser who) {
        return who == reception ? "/desk/bookings/" : "/bookings/";
    }

    private ResultActions plan(LocalDate first, LocalDate last, String start, String end, String places)
            throws Exception {
        return as(
                manager,
                post("/manage/services/activities/" + tour + "/sessions")
                        .param("firstDay", first.toString())
                        .param("lastDay", last.toString())
                        .param("start", start)
                        .param("end", end)
                        .param("capacity", places));
    }

    private ResultActions setOpen(long sessionId, boolean open) throws Exception {
        return as(
                manager,
                post("/manage/services/activities/" + tour + "/sessions/" + sessionId + "/open")
                        .param("value", String.valueOf(open)));
    }

    private ResultActions save(String url, String name, String price) throws Exception {
        return as(
                manager,
                post(url)
                        .param("kind", "POOL")
                        .param("nameEn", name)
                        .param("nameAr", "اسم")
                        .param("price", price));
    }

    private long session(LocalDateTime start, int places) {
        jdbc.sql("INSERT INTO activity_session (activity_id, starts_at, ends_at, capacity) VALUES (?, ?, ?, ?)")
                .params(tour, start, start.plusHours(1), places)
                .update();
        return lastId("activity_session");
    }

    private void sessionBegan() {
        jdbc.sql("UPDATE activity_session SET starts_at = ?, ends_at = ? WHERE id = ?")
                .params(now().minusHours(1), now().plusHours(1), session)
                .update();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(hotels.get().timeZone()).withNano(0);
    }
}
