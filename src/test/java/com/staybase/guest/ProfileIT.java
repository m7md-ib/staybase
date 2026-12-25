package com.staybase.guest;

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
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** Nationality, food preferences, allergies and the note of the staff. */
class ProfileIT extends HotelTestBase {

    @Autowired
    HotelRepository hotels;

    @Test
    void whatTheGuestWritesReachesReceptionOnly() throws Exception {
        String number = book(saraGuest, room101, ARRIVAL, 1);
        profile(sara, "JO", "VEGETARIAN", "Peanuts").andExpect(redirectedUrl("/profile?saved"));
        as(sara, get("/profile"))
                .andExpect(content().string(containsString("Peanuts")))
                .andExpect(content().string(containsString("value=\"JO\" selected")));
        assertThat(count("guest WHERE nationality = 'JO' AND LOCATE('Peanuts', allergies_cipher) = 0"))
                .isEqualTo(1);
        as(reception, get("/desk/bookings/" + number))
                .andExpect(content().string(containsString("Peanuts")))
                .andExpect(content().string(containsString("Vegetarian")));
        as(manager, get("/manage/bookings/" + number)).andExpect(content().string(not(containsString("Peanuts"))));
        as(omar, get("/profile")).andExpect(content().string(not(containsString("Peanuts"))));

        profile(sara, "", "", " ").andExpect(redirectedUrl("/profile?saved"));
        assertThat(count("guest WHERE nationality IS NULL AND diet IS NULL AND allergies_cipher IS NULL"))
                .isEqualTo(2);
    }

    @Test
    void theStaffNoteStaysHiddenFromTheGuest() throws Exception {
        String number = book(saraGuest, room101, hotels.get().today(), 1);
        as(
                        reception,
                        post("/desk/guests/" + saraGuest)
                                .param("fullName", "Sara Haddad")
                                .param("email", "sara@example.com")
                                .param("phone", "+15550100003")
                                .param("profile.diet", "VEGAN")
                                .param("profile.allergies", "Milk")
                                .param("staffNote", "Likes a quiet floor"))
                .andExpect(redirectedUrl("/desk/guests/" + saraGuest + "?saved"));
        for (String page : List.of("/desk/guests/" + saraGuest, "/desk/bookings/" + number)) {
            as(reception, get(page)).andExpect(content().string(containsString("Likes a quiet floor")));
        }
        as(reception, get("/desk/bookings/" + number + "/check-in"))
                .andExpect(content().string(containsString("Likes a quiet floor")));
        for (String page : List.of("/profile", "/bookings/" + number)) {
            as(sara, get(page)).andExpect(content().string(not(containsString("quiet floor"))));
        }
        as(manager, get("/manage/bookings/" + number)).andExpect(content().string(not(containsString("quiet floor"))));

        // A guest cannot write it either, and saving the profile keeps it.
        as(sara, post("/profile").param("staffNote", "VIP")).andExpect(redirectedUrl("/profile?saved"));
        assertThat(count("guest WHERE staff_note = 'Likes a quiet floor'")).isEqualTo(1);
    }

    @Test
    void allergiesAreShownWithFoodOrdersOnly() throws Exception {
        profile(sara, "", "", "Peanuts");
        String number = book(saraGuest, room101, hotels.get().today(), 1);
        checkIn(number, room101);
        order(number, item("CLEANING"));
        as(reception, get("/desk/requests")).andExpect(content().string(not(containsString("Peanuts"))));
        order(number, item("FOOD"));
        as(reception, get("/desk/requests")).andExpect(content().string(containsString("Peanuts")));
    }

    @Test
    void wrongValuesAreExplained() throws Exception {
        profile(sara, "ZZ", "", "").andExpect(content().string(containsString("Choose a country from the list")));
        profile(sara, "", "", "x".repeat(301)).andExpect(content().string(containsString("too long")));
        // The longest text in Arabic still fits when encrypted.
        profile(sara, "", "", "ح".repeat(300)).andExpect(redirectedUrl("/profile?saved"));
    }

    @Test
    void onlyGuestsHaveAProfilePage() throws Exception {
        for (SignedInUser who : List.of(reception, manager)) {
            as(who, get("/profile")).andExpect(status().isForbidden());
        }
    }

    private ResultActions profile(SignedInUser who, String nationality, String diet, String allergies)
            throws Exception {
        return as(
                who,
                post("/profile")
                        .param("nationality", nationality)
                        .param("diet", diet)
                        .param("allergies", allergies));
    }

    private long item(String category) {
        jdbc.sql("INSERT INTO service_item (category, name_en, name_ar, price) VALUES (?, 'Item', 'صنف', 1)")
                .param(category)
                .update();
        return lastId("service_item");
    }

    private void order(String number, long item) throws Exception {
        as(
                        sara,
                        post("/bookings/" + number + "/services")
                                .param("quantities[" + item + "]", "1")
                                .param("key", UUID.randomUUID().toString()))
                .andExpect(redirectedUrl("/bookings/" + number + "/services?sent"));
    }
}
