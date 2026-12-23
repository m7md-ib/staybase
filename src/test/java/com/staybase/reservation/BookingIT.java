package com.staybase.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.staybase.account.AppUser;
import com.staybase.account.Role;
import com.staybase.account.SignedInUser;
import com.staybase.mail.Mailer;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** F9 to F15 through real HTTP handling and MySQL. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
class BookingIT {

    private static final LocalDate ARRIVAL = LocalDate.now(ZoneOffset.UTC).plusDays(30);

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    BookingEmailJob emailJob;

    @MockitoBean
    Mailer mailer;

    private SignedInUser reception;
    private SignedInUser manager;
    private SignedInUser sara;
    private SignedInUser omar;
    private long saraGuest;
    private long omarGuest;
    private long room101;
    private long room102;

    @BeforeEach
    void twoRoomsAndTwoGuests() {
        empty();
        reception = account("desk", Role.RECEPTIONIST, 1);
        manager = account("boss", Role.MANAGER, 2);
        sara = account("sara", Role.GUEST, 3);
        omar = account("omar", Role.GUEST, 4);
        saraGuest = guest("Sara Haddad", sara);
        omarGuest = guest("Omar Nasser", omar);
        jdbc.sql("INSERT INTO room_type (name_en, name_ar) VALUES ('Double', 'مزدوجة')")
                .update();
        room101 = room("101");
        room102 = room("102");
    }

    @AfterEach
    void empty() {
        String database = jdbc.sql("SELECT DATABASE()").query(String.class).single();
        assertThat(database).as("these tests delete all bookings").endsWith("_test");
        for (String table : new String[] {
            "booking_email",
            "reservation_night",
            "reservation",
            "seasonal_rate",
            "room",
            "room_type",
            "password_reset_token",
            "employee",
            "guest",
            "app_user"
        }) {
            jdbc.sql("DELETE FROM " + table).update();
        }
    }

    @Test
    void anyoneCanSearchAndEqualRoomsAreOneOffer() throws Exception {
        String page = search(ARRIVAL, 2, 2)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(page).contains("132.00 USD").doesNotContain(">101<");
        assertThat(page.split("class=\"offer\"", -1)).hasSize(2);
    }

    @Test
    void searchLeavesOutTakenSmallAndOutOfServiceRooms() throws Exception {
        book(saraGuest, room101, ARRIVAL, 2);
        deskSearch(ARRIVAL.plusDays(1), 1, 2)
                .andExpect(content().string(not(containsString(">101<"))))
                .andExpect(content().string(containsString(">102<")));
        jdbc.sql("UPDATE room SET status = 'OUT_OF_SERVICE' WHERE id = ?")
                .param(room102)
                .update();
        deskSearch(ARRIVAL.plusDays(1), 1, 2).andExpect(content().string(containsString("No rooms are free")));
        deskSearch(ARRIVAL.plusDays(10), 1, 3).andExpect(content().string(containsString("No rooms are free")));
    }

    @ParameterizedTest
    @CsvSource({
        "-1, 2, 2, The check-in date has passed",
        "5, 0, 2, The check-out date must be after",
        "800, 2, 2, two years ahead",
        "5, 2, 0, Enter a number between 1 and 20"
    })
    void impossibleStaysAreExplained(int fromToday, int nights, int guests, String message) throws Exception {
        LocalDate checkIn = LocalDate.now(ZoneOffset.UTC).plusDays(fromToday);
        search(checkIn, nights, guests)
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("class=\"error\"")))
                .andExpect(content().string(containsString(message)));
    }

    @Test
    void receptionBooksAndEveryoneSeesTheRightThing() throws Exception {
        String number = book(saraGuest, room101, ARRIVAL, 2);
        assertThat(number).matches("[2-9A-HJ-NP-Z]{10}");
        assertThat(statusOf(number)).isEqualTo("CONFIRMED");
        assertThat(count("reservation_night WHERE blocks_room = 1")).isEqualTo(2);

        as(reception, get("/desk/bookings/" + number))
                .andExpect(content().string(containsString("Sara Haddad")))
                .andExpect(content().string(containsString("132.00 USD")));
        as(manager, get("/manage/bookings/" + number))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/change"))))
                .andExpect(content().string(not(containsString("/cancel"))));
        as(sara, get("/bookings")).andExpect(content().string(containsString(number)));
        as(sara, get("/bookings/" + number)).andExpect(content().string(not(containsString(">101<"))));
    }

    @Test
    void aGuestCannotReachAnotherGuestsBooking() throws Exception {
        String number = book(saraGuest, room101, ARRIVAL, 2);
        as(omar, get("/bookings")).andExpect(content().string(not(containsString(number))));
        for (String page : List.of("", "/change", "/cancel")) {
            as(omar, get("/bookings/" + number + page)).andExpect(status().isNotFound());
        }
        as(omar, post("/bookings/" + number + "/cancel")).andExpect(status().isNotFound());
        as(omar, stay(post("/bookings/" + number + "/change"), room102, ARRIVAL, 1))
                .andExpect(status().isNotFound());
        as(omar, get("/desk/bookings/" + number)).andExpect(status().isForbidden());
        as(manager, post("/desk/bookings/" + number + "/cancel")).andExpect(status().isForbidden());
        assertThat(statusOf(number)).isEqualTo("CONFIRMED");
    }

    @Test
    void takenNightsAreRefusedButTheDayOfDepartureIsFree() throws Exception {
        book(saraGuest, room101, ARRIVAL, 2);
        tryToBook(omarGuest, room101, ARRIVAL.plusDays(1), 2)
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("no longer free")));
        assertThat(count("reservation")).isEqualTo(1);
        book(omarGuest, room101, ARRIVAL.plusDays(2), 1);
        book(omarGuest, room101, ARRIVAL.minusDays(1), 1);
    }

    @Test
    void theDatabaseItselfRefusesASecondBookingOfTheSameNight() throws Exception {
        book(saraGuest, room101, ARRIVAL, 1);
        String other = book(omarGuest, room101, ARRIVAL.plusDays(5), 1);
        assertThatThrownBy(() -> jdbc.sql("""
                                INSERT INTO reservation_night (reservation_id, stay_date, room_id, price)
                                SELECT id, ?, room_id, 1 FROM reservation WHERE booking_number = ?
                                """).params(ARRIVAL, other).update())
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void fiftyAttemptsAtOnceMakeOneBooking() throws Exception {
        List<String> results = atOnce(IntStream.range(0, 50)
                .<Callable<String>>mapToObj(i ->
                        () -> tryToBook(i % 2 == 0 ? saraGuest : omarGuest, room101, ARRIVAL.plusDays(i % 3), 3)
                                .andReturn()
                                .getResponse()
                                .getRedirectedUrl())
                .toList());
        assertThat(results.stream().filter(url -> url != null)).hasSize(1);
        assertThat(count("reservation")).isEqualTo(1);
        assertThat(count("reservation_night")).isEqualTo(3);
        assertThat(count("booking_email")).isEqualTo(1);
    }

    @Test
    void swappingRoomsAtOnceNeverDoubleBooks() throws Exception {
        String first = book(saraGuest, room101, ARRIVAL, 2);
        String second = book(omarGuest, room102, ARRIVAL, 2);
        List<Integer> answers = atOnce(IntStream.range(0, 20)
                .<Callable<Integer>>mapToObj(i -> () -> as(
                                reception,
                                stay(
                                        post("/desk/bookings/" + (i % 2 == 0 ? first : second) + "/change"),
                                        i % 2 == 0 ? room102 : room101,
                                        ARRIVAL,
                                        2))
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .toList());
        assertThat(answers).containsOnly(200);
        assertThat(count("reservation_night WHERE blocks_room = 1")).isEqualTo(4);
    }

    @Test
    void changeMovesTheNightsAndTakesTodaysPrice() throws Exception {
        String number = book(saraGuest, room101, ARRIVAL, 2);
        jdbc.sql("UPDATE room SET price_per_night = 100").update();
        as(sara, get("/bookings/" + number)).andExpect(content().string(containsString("132.00 USD")));

        // Overlaps its own old nights, which must not count as taken.
        as(sara, stay(post("/bookings/" + number + "/change"), room101, ARRIVAL.plusDays(1), 3))
                .andExpect(redirectedUrl("/bookings/" + number + "?changed"));
        as(sara, get("/bookings/" + number)).andExpect(content().string(containsString("330.00 USD")));
        assertThat(count("reservation_night")).isEqualTo(3);
        book(omarGuest, room101, ARRIVAL, 1);
    }

    @Test
    void refusedChangeKeepsTheOldBooking() throws Exception {
        String number = book(saraGuest, room101, ARRIVAL, 2);
        book(omarGuest, room102, ARRIVAL, 2);
        as(sara, stay(post("/bookings/" + number + "/change"), room102, ARRIVAL, 2))
                .andExpect(content().string(containsString("no longer free")));
        assertThat(count("reservation_night WHERE room_id = " + room101)).isEqualTo(2);
    }

    @Test
    void cancellationFreesTheRoomAndKeepsTheHistory() throws Exception {
        String number = book(saraGuest, room101, ARRIVAL, 2);
        as(sara, post("/bookings/" + number + "/cancel"))
                .andExpect(redirectedUrl("/bookings/" + number + "?cancelled"));
        assertThat(statusOf(number)).isEqualTo("CANCELLED");
        as(sara, get("/bookings/" + number)).andExpect(content().string(containsString("132.00 USD")));
        book(omarGuest, room101, ARRIVAL, 2);
        as(sara, post("/bookings/" + number + "/cancel")).andExpect(redirectedUrl("/bookings/" + number + "?late"));
        as(sara, stay(post("/bookings/" + number + "/change"), room102, ARRIVAL, 2))
                .andExpect(content().string(containsString("cannot be changed now")));
    }

    @Test
    void lessThanADayBeforeCheckInOnlyReceptionCancels() throws Exception {
        String number = book(saraGuest, room101, LocalDate.now(ZoneOffset.UTC), 2);
        as(sara, post("/bookings/" + number + "/cancel")).andExpect(redirectedUrl("/bookings/" + number + "?late"));
        as(reception, stay(post("/desk/bookings/" + number + "/change"), room102, ARRIVAL, 2))
                .andExpect(content().string(containsString("cannot be changed now")));
        as(reception, post("/desk/bookings/" + number + "/cancel"))
                .andExpect(redirectedUrl("/desk/bookings/" + number + "?cancelled"));
    }

    @Test
    void staffFilterBookings() throws Exception {
        String saras = book(saraGuest, room101, ARRIVAL, 2);
        String omars = book(omarGuest, room102, ARRIVAL.plusDays(5), 2);
        as(omar, post("/bookings/" + omars + "/cancel"));

        list("text", "hadd").andExpect(shows(saras, omars));
        list("text", omars.toLowerCase()).andExpect(shows(omars, saras));
        list("text", "%").andExpect(content().string(containsString("No bookings match")));
        list("status", "CANCELLED").andExpect(shows(omars, saras));
        list("from", ARRIVAL.plusDays(1).toString()).andExpect(shows(omars, saras));
        list("to", ARRIVAL.toString()).andExpect(shows(saras, omars));
        list("from", "nonsense").andExpect(status().isOk()).andExpect(content().string(containsString(saras)));
    }

    @Test
    void managerIsToldAboutBookingsOfARoom() throws Exception {
        String number = book(saraGuest, room101, ARRIVAL, 2);
        as(manager, post("/manage/rooms/" + room101 + "/out-of-service").param("value", "true"))
                .andExpect(redirectedUrl("/manage/rooms"))
                .andExpect(result ->
                        assertThat(result.getFlashMap().get("upcoming")).isEqualTo(1L));
        as(reception, get("/desk/bookings/" + number)).andExpect(content().string(containsString("is out of service")));

        long type = jdbc.sql("SELECT id FROM room_type").query(Long.class).single();
        as(
                        manager,
                        post("/manage/rooms/" + room101)
                                .param("roomNumber", "101")
                                .param("roomTypeId", String.valueOf(type))
                                .param("floor", "1")
                                .param("capacity", "1")
                                .param("pricePerNight", "60"))
                .andExpect(content().string(containsString("has more guests")));
    }

    @Test
    void emailIsSentOnceInTheGuestsLanguage() throws Exception {
        String number = book(saraGuest, room101, ARRIVAL, 2);
        verifyNoInteractions(mailer);
        emailJob.sendDue();
        emailJob.sendDue();
        verify(mailer).send(eq("sara@example.com"), contains(number), contains("132.00 USD"));
        assertThat(count("booking_email WHERE status = 'SENT'")).isEqualTo(1);
    }

    @Test
    void emailWithoutAnAccountHasBothLanguages() throws Exception {
        jdbc.sql("UPDATE guest SET user_id = NULL").update();
        book(saraGuest, room101, ARRIVAL, 2);
        emailJob.sendDue();
        verify(mailer).send(any(), contains(" | "), contains("Check-in"));
    }

    @Test
    void mailOutageKeepsTheBookingAndTriesAgainLater() throws Exception {
        doThrow(new MailSendException("down")).when(mailer).send(any(), any(), any());
        String number = book(saraGuest, room101, ARRIVAL, 2);
        emailJob.sendDue();
        assertThat(statusOf(number)).isEqualTo("CONFIRMED");
        assertThat(count("booking_email WHERE status = 'PENDING' AND attempts = 1"
                        + " AND next_attempt_at BETWEEN UTC_TIMESTAMP(6) + INTERVAL 50 SECOND"
                        + " AND UTC_TIMESTAMP(6) + INTERVAL 61 SECOND"))
                .isEqualTo(1);
        jdbc.sql("UPDATE booking_email SET attempts = 7, next_attempt_at = UTC_TIMESTAMP(6)")
                .update();
        emailJob.sendDue();
        assertThat(count("booking_email WHERE status = 'FAILED'")).isEqualTo(1);
    }

    @Test
    void everyPageWorksInArabic() throws Exception {
        String number = book(saraGuest, room101, ARRIVAL, 2);
        String dates = "?guests=2&checkIn=" + ARRIVAL + "&checkOut=" + ARRIVAL.plusDays(1);
        for (String page : List.of("/search" + dates, "/bookings", "/bookings/" + number)) {
            arabic(sara, page);
        }
        for (String page : List.of(
                "/desk/bookings",
                "/desk/bookings/" + number + "/change" + dates,
                "/desk/bookings/" + number + "/cancel",
                "/desk/guests",
                "/desk/guests/new",
                "/desk/guests/" + saraGuest,
                "/desk/guests/" + saraGuest + "/book" + dates)) {
            arabic(reception, page);
        }
    }

    private void arabic(SignedInUser who, String page) throws Exception {
        String separator = page.contains("?") ? "&" : "?";
        mvc.perform(get(page + separator + "lang=ar").with(user(who)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("dir=\"rtl\"")))
                .andExpect(content().string(not(containsString("??"))));
    }

    private static ResultMatcher shows(String shown, String hidden) {
        return result -> assertThat(result.getResponse().getContentAsString())
                .contains(shown)
                .doesNotContain(hidden);
    }

    private ResultActions list(String filter, String value) throws Exception {
        return as(reception, get("/desk/bookings").param(filter, value));
    }

    private ResultActions search(LocalDate checkIn, int nights, int guests) throws Exception {
        return mvc.perform(dates(get("/search"), checkIn, nights, guests).param("lang", "en"));
    }

    private ResultActions deskSearch(LocalDate checkIn, int nights, int guests) throws Exception {
        return as(reception, dates(get("/desk/guests/" + saraGuest + "/book"), checkIn, nights, guests));
    }

    private String book(long guest, long room, LocalDate checkIn, int nights) throws Exception {
        String url = tryToBook(guest, room, checkIn, nights)
                .andReturn()
                .getResponse()
                .getRedirectedUrl();
        assertThat(url).as("booking succeeds").isNotNull();
        return url.replaceAll("/desk/bookings/(\\w+)\\?booked", "$1");
    }

    private ResultActions tryToBook(long guest, long room, LocalDate checkIn, int nights) throws Exception {
        return as(reception, stay(post("/desk/guests/" + guest + "/book"), room, checkIn, nights));
    }

    private static MockHttpServletRequestBuilder stay(
            MockHttpServletRequestBuilder request, long room, LocalDate checkIn, int nights) {
        return dates(request, checkIn, nights, 2).param("roomId", String.valueOf(room));
    }

    private static MockHttpServletRequestBuilder dates(
            MockHttpServletRequestBuilder request, LocalDate checkIn, int nights, int guests) {
        return request.param("checkIn", checkIn.toString())
                .param("checkOut", checkIn.plusDays(nights).toString())
                .param("guests", String.valueOf(guests));
    }

    private ResultActions as(SignedInUser who, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user(who)).with(csrf()).param("lang", "en"));
    }

    private static <T> List<T> atOnce(List<Callable<T>> attempts) throws Exception {
        var start = new CyclicBarrier(attempts.size());
        try (var threads = Executors.newFixedThreadPool(attempts.size())) {
            List<Future<T>> running = threads.invokeAll(attempts.stream()
                    .<Callable<T>>map(attempt -> () -> {
                        start.await();
                        return attempt.call();
                    })
                    .toList());
            var results = new ArrayList<T>();
            for (Future<T> result : running) {
                results.add(result.get());
            }
            return results;
        }
    }

    private SignedInUser account(String name, Role role, int digit) {
        var account = new AppUser(name + "@example.com", "+1555010000" + digit, "unused", role, "en");
        jdbc.sql("INSERT INTO app_user (email, phone, password_hash, role, language) VALUES (?, ?, 'unused', ?, 'en')")
                .params(account.getEmail(), account.getPhone(), role.name())
                .update();
        ReflectionTestUtils.setField(account, "id", lastId("app_user"));
        return new SignedInUser(account);
    }

    private long guest(String name, SignedInUser account) {
        jdbc.sql("INSERT INTO guest (user_id, full_name, email, phone) VALUES (?, ?, ?, '+15550100001')")
                .params(account.getId(), name, account.getUsername())
                .update();
        return lastId("guest");
    }

    private long room(String number) {
        jdbc.sql("""
                        INSERT INTO room (room_number, room_type_id, floor, capacity, price_per_night)
                        SELECT ?, id, 1, 2, 60 FROM room_type
                        """).param(number).update();
        return lastId("room");
    }

    private long lastId(String table) {
        return jdbc.sql("SELECT MAX(id) FROM " + table).query(Long.class).single();
    }

    private String statusOf(String number) {
        return jdbc.sql("SELECT status FROM reservation WHERE booking_number = ?")
                .param(number)
                .query(String.class)
                .single();
    }

    private int count(String from) {
        return jdbc.sql("SELECT COUNT(*) FROM " + from).query(Integer.class).single();
    }
}
