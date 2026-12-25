package com.staybase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import com.staybase.account.AppUser;
import com.staybase.account.Role;
import com.staybase.account.SignedInUser;
import com.staybase.mail.Mailer;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Two equal rooms, two guests with accounts, and staff, in the real application with MySQL. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
public abstract class HotelTestBase {

    protected static final LocalDate ARRIVAL = LocalDate.now(ZoneOffset.UTC).plusDays(30);

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcClient jdbc;

    @MockitoBean
    protected Mailer mailer;

    protected SignedInUser reception;
    protected SignedInUser manager;
    protected SignedInUser sara;
    protected SignedInUser omar;
    protected long saraGuest;
    protected long omarGuest;
    protected long room101;
    protected long room102;

    @BeforeEach
    protected void twoRoomsAndTwoGuests() {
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
    protected void empty() {
        String database = jdbc.sql("SELECT DATABASE()").query(String.class).single();
        assertThat(database).as("these tests delete all bookings").endsWith("_test");
        for (String table : new String[] {
            "review",
            "notification",
            "service_request_item",
            "service_request",
            "service_item",
            "activity_booking",
            "activity_session",
            "activity",
            "invoice_line",
            "invoice",
            "booking_email",
            "payment WHERE refunds_payment_id IS NOT NULL",
            "payment",
            "reservation_night",
            "reservation",
            "seasonal_rate",
            "room_log",
            "room",
            "room_type",
            "password_reset_token",
            "evaluation",
            "staff_task",
            "work_shift",
            "employee",
            "guest",
            "app_user"
        }) {
            jdbc.sql("DELETE FROM " + table).update();
        }
    }

    protected String book(long guest, long room, LocalDate checkIn, int nights) throws Exception {
        String url = tryToBook(guest, room, checkIn, nights)
                .andReturn()
                .getResponse()
                .getRedirectedUrl();
        assertThat(url).as("booking succeeds").isNotNull();
        return url.replaceAll("/desk/bookings/(\\w+)\\?booked", "$1");
    }

    protected ResultActions tryToBook(long guest, long room, LocalDate checkIn, int nights) throws Exception {
        return as(reception, stay(post("/desk/guests/" + guest + "/book"), room, checkIn, nights));
    }

    protected ResultActions checkIn(String number, long room) throws Exception {
        return as(
                reception,
                post("/desk/bookings/" + number + "/check-in")
                        .param("roomId", String.valueOf(room))
                        .param("idType", "PASSPORT")
                        .param("idNumber", "ab 123456"));
    }

    protected ResultActions checkOut(String number) throws Exception {
        return as(reception, post("/desk/bookings/" + number + "/check-out"));
    }

    protected void pay(String number, String amount) throws Exception {
        as(
                        reception,
                        post("/desk/bookings/" + number + "/pay")
                                .param("amount", amount)
                                .param("method", "CASH")
                                .param("key", UUID.randomUUID().toString()))
                .andExpect(redirectedUrl("/desk/bookings/" + number + "?recorded"));
    }

    protected static MockHttpServletRequestBuilder stay(
            MockHttpServletRequestBuilder request, long room, LocalDate checkIn, int nights) {
        return dates(request, checkIn, nights, 2).param("roomId", String.valueOf(room));
    }

    protected static MockHttpServletRequestBuilder dates(
            MockHttpServletRequestBuilder request, LocalDate checkIn, int nights, int guests) {
        return request.param("checkIn", checkIn.toString())
                .param("checkOut", checkIn.plusDays(nights).toString())
                .param("guests", String.valueOf(guests));
    }

    protected ResultActions as(SignedInUser who, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user(who)).with(csrf()).param("lang", "en"));
    }

    protected static <T> List<T> atOnce(List<Callable<T>> attempts) throws Exception {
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

    protected SignedInUser account(String name, Role role, int digit) {
        var account = new AppUser(name + "@example.com", "+1555010000" + digit, "unused", role, "en");
        jdbc.sql("INSERT INTO app_user (email, phone, password_hash, role, language) VALUES (?, ?, 'unused', ?, 'en')")
                .params(account.getEmail(), account.getPhone(), role.name())
                .update();
        ReflectionTestUtils.setField(account, "id", lastId("app_user"));
        return new SignedInUser(account);
    }

    protected long guest(String name, SignedInUser account) {
        jdbc.sql("INSERT INTO guest (user_id, full_name, email, phone) VALUES (?, ?, ?, '+15550100001')")
                .params(account.getId(), name, account.getUsername())
                .update();
        return lastId("guest");
    }

    protected long room(String number) {
        jdbc.sql("""
                        INSERT INTO room (room_number, room_type_id, floor, capacity, price_per_night)
                        SELECT ?, id, 1, 2, 60 FROM room_type
                        """).param(number).update();
        return lastId("room");
    }

    protected long lastId(String table) {
        return jdbc.sql("SELECT MAX(id) FROM " + table).query(Long.class).single();
    }

    protected String statusOf(String number) {
        return jdbc.sql("SELECT status FROM reservation WHERE booking_number = ?")
                .param(number)
                .query(String.class)
                .single();
    }

    protected int count(String from) {
        return jdbc.sql("SELECT COUNT(*) FROM " + from).query(Integer.class).single();
    }
}
