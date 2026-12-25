package com.staybase.roomservice;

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
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** F21, F22, F23 and F26: ordering, handling, notifications, prices, and what it does to the bill. */
class RoomServiceIT extends HotelTestBase {

    @Autowired
    HotelRepository hotels;

    private LocalDate today;
    private long tea;
    private long cleaning;
    /** Sara's stay in room 101: two nights, 132.00 with tax. */
    private String number;

    @BeforeEach
    void saraIsInHerRoom() throws Exception {
        today = hotels.get().today();
        tea = item("FOOD", "Tea", "شاي", "1.50");
        cleaning = item("CLEANING", "Room cleaning", "تنظيف الغرفة", "0");
        number = book(saraGuest, room101, today, 2);
        checkIn(number, room101);
    }

    @Test
    void anOrderFromTheRoomToTheInvoice() throws Exception {
        as(sara, get("/bookings/" + number)).andExpect(content().string(containsString("/services\"")));
        as(sara, get("/bookings/" + number + "/services"))
                .andExpect(content().string(containsString("Tea")))
                .andExpect(content().string(containsString("1.50 USD")))
                .andExpect(content().string(containsString("Free")));
        as(
                        sara,
                        post("/bookings/" + number + "/services")
                                .param("quantities[" + tea + "]", "2")
                                .param("quantities[" + cleaning + "]", "1")
                                .param("note", "No <b>sugar</b>")
                                .param("key", key()))
                .andExpect(redirectedUrl("/bookings/" + number + "/services?sent"));
        // The food and the cleaning are two orders, finished by different people.
        alerts(reception, 2);
        as(reception, get("/desk/requests"))
                .andExpect(content().string(containsString("Sara Haddad")))
                .andExpect(content().string(containsString("Room cleaning")))
                .andExpect(content().string(containsString("No &lt;b&gt;sugar&lt;/b&gt;")));

        long food = request();
        change(food - 1, "COMPLETED");
        change(food, "IN_PROGRESS");
        alerts(reception, 0);
        change(food, "COMPLETED");
        alerts(sara, 3);
        as(sara, get("/notifications"))
                .andExpect(content().string(containsString("We are working on your order")))
                .andExpect(content().string(containsString("Your order is complete")))
                .andExpect(content().string(containsString(">Tea<")))
                .andExpect(content().string(containsString("unread")));
        alerts(sara, 0);
        as(sara, get("/notifications")).andExpect(content().string(not(containsString("unread"))));

        as(sara, get("/bookings/" + number)).andExpect(content().string(containsString("135.30 USD")));
        pay(number, "132.00");
        checkOut(number).andExpect(redirectedUrl("/desk/bookings/" + number + "/check-out"));
        pay(number, "3.30");
        checkOut(number).andExpect(redirectedUrl("/desk/bookings/" + number + "/invoice?left"));
        jdbc.sql("UPDATE service_item SET price = 99, name_en = 'Coffee'").update();
        as(sara, get("/bookings/" + number + "/invoice"))
                .andExpect(content().string(containsString("Tea / شاي")))
                .andExpect(content().string(containsString("2 × 1.50 USD")))
                .andExpect(content().string(containsString("135.30 USD")))
                .andExpect(content().string(not(containsString("Room cleaning"))));
        assertThat(count("invoice WHERE subtotal = 123 AND tax = 12.3 AND total = 135.3"))
                .isEqualTo(1);
    }

    @Test
    void onlyDuringTheStay() throws Exception {
        String later = book(omarGuest, room102, today, 1);
        as(omar, get("/bookings/" + later)).andExpect(content().string(not(containsString("/services\""))));
        as(omar, get("/bookings/" + later + "/services")).andExpect(redirectedUrl("/bookings/" + later));
        order(omar, "/bookings/" + later, tea, "1").andExpect(content().string(containsString("only during the stay")));

        pay(number, "132.00");
        checkOut(number);
        assertThat(statusOf(number)).isEqualTo("CHECKED_OUT");
        order(sara, "/bookings/" + number, tea, "1")
                .andExpect(content().string(containsString("only during the stay")));
        assertThat(count("service_request")).isZero();
    }

    @Test
    void eachRoleDoesOnlyItsPart() throws Exception {
        order(omar, "/bookings/" + number, tea, "1").andExpect(status().isNotFound());
        as(omar, get("/bookings/" + number + "/services")).andExpect(status().isNotFound());
        order(sara, "/desk/bookings/" + number, tea, "1").andExpect(status().isForbidden());
        assertThat(count("service_request")).isZero();

        order(sara, "/bookings/" + number, tea, "1");
        for (SignedInUser other : List.of(sara, manager)) {
            as(other, get("/desk/requests")).andExpect(status().isForbidden());
            as(other, post("/desk/requests/" + request() + "/status").param("status", "COMPLETED"))
                    .andExpect(status().isForbidden());
        }
        for (SignedInUser other : List.of(sara, reception)) {
            as(other, get("/manage/services")).andExpect(status().isForbidden());
            as(other, post("/manage/services/" + tea + "/active").param("value", "false"))
                    .andExpect(status().isForbidden());
        }
        as(reception, get("/notifications")).andExpect(status().isForbidden());
        mvc.perform(get("/alerts")).andExpect(status().is3xxRedirection());
        alerts(manager, 0);
        assertThat(requestStatus()).isEqualTo("RECEIVED");
        change(request(), "COMPLETED");
        alerts(omar, 0);
    }

    @Test
    void receptionOrdersForAGuestWithoutAnAccount() throws Exception {
        jdbc.sql("UPDATE guest SET user_id = NULL WHERE id = ?")
                .param(saraGuest)
                .update();
        order(reception, "/desk/bookings/" + number, tea, "1")
                .andExpect(redirectedUrl("/desk/bookings/" + number + "/services?sent"));
        change(request(), "COMPLETED");
        assertThat(requestStatus()).isEqualTo("COMPLETED");
        assertThat(count("notification")).isZero();
    }

    @Test
    void wrongOrdersAreRefused() throws Exception {
        String booking = "/bookings/" + number;
        order(sara, booking, tea, "").andExpect(content().string(containsString("Choose at least one")));
        order(sara, booking, tea, "0").andExpect(content().string(containsString("Choose at least one")));
        order(sara, booking, tea, "-1").andExpect(content().string(containsString("from 0 to 20")));
        order(sara, booking, tea, "21").andExpect(content().string(containsString("from 0 to 20")));
        order(sara, booking, tea, "two").andExpect(content().string(containsString("Enter a valid value")));
        order(sara, booking, 0, "1").andExpect(content().string(containsString("no longer offered")));
        as(manager, post("/manage/services/" + tea + "/active").param("value", "false"));
        order(sara, booking, tea, "1").andExpect(content().string(containsString("no longer offered")));
        as(sara, get(booking + "/services")).andExpect(content().string(not(containsString("Tea"))));
        assertThat(count("service_request")).isZero();
    }

    @Test
    void statusMovesOnlyForwardAndTellsTheGuestOnce() throws Exception {
        order(sara, "/bookings/" + number, tea, "1");
        change(request(), "RECEIVED");
        change(request(), "IN_PROGRESS");
        change(request(), "IN_PROGRESS");
        change(request(), "RECEIVED");
        assertThat(requestStatus()).isEqualTo("IN_PROGRESS");
        change(request(), "COMPLETED");
        change(request(), "CANCELLED");
        assertThat(requestStatus()).isEqualTo("COMPLETED");
        assertThat(count("notification")).isEqualTo(2);
        as(reception, post("/desk/requests/0/status").param("status", "COMPLETED"))
                .andExpect(status().isNotFound());
    }

    @Test
    void openOrdersHoldTheCheckOut() throws Exception {
        order(sara, "/bookings/" + number, cleaning, "1");
        pay(number, "132.00");
        as(reception, get("/desk/bookings/" + number + "/check-out"))
                .andExpect(content().string(containsString("Open room service requests: 1")));
        checkOut(number);
        assertThat(statusOf(number)).isEqualTo("CHECKED_IN");
        change(request(), "CANCELLED");
        checkOut(number);
        assertThat(statusOf(number)).isEqualTo("CHECKED_OUT");
    }

    @Test
    void aCancelledOrderGivesTheMoneyBack() throws Exception {
        order(sara, "/bookings/" + number, tea, "2");
        String page = as(sara, post("/bookings/" + number + "/pay"))
                .andReturn()
                .getResponse()
                .getRedirectedUrl();
        mvc.perform(post(URI.create(page)).param("card", "4242").with(csrf()));
        assertThat(count("payment WHERE kind = 'CHARGE' AND status = 'SUCCEEDED' AND amount = 135.3"))
                .isEqualTo(1);
        change(request(), "CANCELLED");
        assertThat(count("payment WHERE kind = 'REFUND' AND amount = 3.3")).isEqualTo(1);
        as(sara, get("/bookings/" + number)).andExpect(content().string(not(containsString("2 × 1.50"))));
    }

    @Test
    void sendingTheSameFormTwiceOrdersOnce() throws Exception {
        String key = key();
        Callable<Integer> send = () -> as(
                        sara,
                        post("/bookings/" + number + "/services")
                                .param("quantities[" + tea + "]", "1")
                                .param("key", key))
                .andReturn()
                .getResponse()
                .getStatus();
        assertThat(atOnce(Collections.nCopies(5, send))).containsOnly(302);
        assertThat(count("service_request")).isEqualTo(1);
    }

    /** Either the order is first and holds the check-out, or it is too late: never an order missing from the bill. */
    @Test
    void anOrderDuringCheckOutIsNeverLost() throws Exception {
        pay(number, "132.00");
        for (int round = 0; round < 10; round++) {
            atOnce(List.of(() -> order(sara, "/bookings/" + number, tea, "1"), () -> checkOut(number)));
            boolean left = statusOf(number).equals("CHECKED_OUT");
            assertThat(count("service_request")).isEqualTo(left ? 0 : 1);
            if (left) {
                jdbc.sql("DELETE FROM invoice_line").update();
                jdbc.sql("DELETE FROM invoice").update();
                jdbc.sql("UPDATE reservation SET status = 'CHECKED_IN'").update();
            } else {
                jdbc.sql("DELETE FROM service_request_item").update();
                jdbc.sql("DELETE FROM service_request").update();
            }
        }
    }

    @Test
    void managerKeepsTheListAndOldOrdersKeepTheirPrice() throws Exception {
        order(sara, "/bookings/" + number, tea, "1");
        save("/manage/services/" + tea, "Green tea", "2.50").andExpect(redirectedUrl("/manage/services?saved"));
        as(sara, get("/bookings/" + number)).andExpect(content().string(containsString("1 × 1.50 USD")));
        as(sara, get("/bookings/" + number + "/services")).andExpect(content().string(containsString("2.50 USD")));

        save("/manage/services", "Soup", "4").andExpect(redirectedUrl("/manage/services?saved"));
        as(manager, get("/manage/services"))
                .andExpect(content().string(containsString("Soup")))
                .andExpect(content().string(containsString("4.00 USD")));
        save("/manage/services", "Bad", "-1").andExpect(content().string(containsString("cannot be less than zero")));
        save("/manage/services", "Bad", "1.555").andExpect(content().string(containsString("more decimals")));
        save("/manage/services", " ", "1").andExpect(content().string(containsString("This field is required")));
        save("/manage/services/0", "None", "1").andExpect(status().isNotFound());
        assertThat(count("service_item")).isEqualTo(3);
    }

    private ResultActions save(String url, String name, String price) throws Exception {
        return as(
                manager,
                post(url)
                        .param("category", "FOOD")
                        .param("nameEn", name)
                        .param("nameAr", "اسم")
                        .param("price", price));
    }

    private ResultActions order(SignedInUser who, String booking, long item, String quantity) throws Exception {
        return as(
                who,
                post(booking + "/services")
                        .param("quantities[" + item + "]", quantity)
                        .param("key", key()));
    }

    private void change(long request, String status) throws Exception {
        as(reception, post("/desk/requests/" + request + "/status").param("status", status))
                .andExpect(redirectedUrl("/desk/requests"));
    }

    private void alerts(SignedInUser who, int count) throws Exception {
        as(who, get("/alerts")).andExpect(content().json("{\"count\":" + count + "}"));
    }

    private long item(String category, String nameEn, String nameAr, String price) {
        jdbc.sql("INSERT INTO service_item (category, name_en, name_ar, price) VALUES (?, ?, ?, ?)")
                .params(category, nameEn, nameAr, price)
                .update();
        return lastId("service_item");
    }

    private long request() {
        return lastId("service_request");
    }

    private String requestStatus() {
        return jdbc.sql("SELECT status FROM service_request")
                .query(String.class)
                .single();
    }

    private static String key() {
        return UUID.randomUUID().toString();
    }
}
