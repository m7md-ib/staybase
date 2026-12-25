package com.staybase.review;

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

/** Reviews of finished stays, and the stay history of a guest. */
class ReviewIT extends HotelTestBase {

    @Autowired
    HotelRepository hotels;

    private LocalDate today;

    @BeforeEach
    void date() {
        today = hotels.get().today();
    }

    @Test
    void aFinishedStayIsReviewedOnceAndSeenByTheHotel() throws Exception {
        String number = finishedStay();
        as(sara, get("/bookings/" + number)).andExpect(content().string(containsString("Rate your stay")));
        review(sara, number, "4", "Quiet <b>room</b>").andExpect(redirectedUrl("/bookings/" + number + "?reviewed"));
        review(sara, number, "1", "Changed my mind").andExpect(redirectedUrl("/bookings/" + number));
        as(sara, get("/bookings/" + number + "/review")).andExpect(redirectedUrl("/bookings/" + number));
        assertThat(count("review WHERE rating = 4")).isEqualTo(1);

        as(sara, get("/bookings/" + number))
                .andExpect(content().string(containsString("4 of 5")))
                .andExpect(content().string(not(containsString("Rate your stay"))));
        as(manager, get("/manage/reviews"))
                .andExpect(content().string(containsString("4.0 of 5")))
                .andExpect(content().string(containsString("Sara Haddad")))
                .andExpect(content().string(containsString("Quiet &lt;b&gt;room&lt;/b&gt;")));
        as(reception, get("/desk/guests/" + saraGuest)).andExpect(content().string(containsString("4 of 5")));
    }

    @Test
    void onlyTheGuestOfAFinishedStayCanReview() throws Exception {
        String number = book(saraGuest, room101, today, 1);
        review(sara, number, "5", "").andExpect(redirectedUrl("/bookings/" + number));
        checkIn(number, room101);
        review(sara, number, "5", "").andExpect(redirectedUrl("/bookings/" + number));
        pay(number, "66");
        checkOut(number);
        review(omar, number, "1", "").andExpect(status().isNotFound());
        review(reception, number, "5", "").andExpect(status().isForbidden());
        review(manager, number, "5", "").andExpect(status().isForbidden());
        for (SignedInUser who : List.of(sara, reception)) {
            as(who, get("/manage/reviews")).andExpect(status().isForbidden());
        }
        assertThat(count("review")).isZero();
    }

    @Test
    void aReviewNeedsARatingFromOneToFive() throws Exception {
        String number = finishedStay();
        for (String rating : List.of("", "0", "6")) {
            review(sara, number, rating, "Text")
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("Choose a rating from 1 to 5")));
        }
        review(sara, number, "5", "x".repeat(1001)).andExpect(content().string(containsString("too long")));
        assertThat(count("review")).isZero();
    }

    @Test
    void theSameReviewSentManyTimesAtOnceIsSavedOnce() throws Exception {
        String number = finishedStay();
        List<Integer> answers = atOnce(Collections.<Callable<Integer>>nCopies(
                10,
                () -> review(sara, number, "5", "Great")
                        .andReturn()
                        .getResponse()
                        .getStatus()));
        assertThat(answers).containsOnly(302);
        assertThat(count("review")).isEqualTo(1);
    }

    @Test
    void historyCountsFinishedStaysOnly() throws Exception {
        String finished = finishedStay();
        String cancelled = book(saraGuest, room102, ARRIVAL, 5);
        as(reception, post("/desk/bookings/" + cancelled + "/cancel"));
        String others = book(omarGuest, room102, ARRIVAL, 5);
        String page = as(reception, get("/desk/guests/" + saraGuest))
                .andExpect(content().string(containsString(finished)))
                .andExpect(content().string(containsString(cancelled)))
                .andExpect(content().string(not(containsString(others))))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(page)
                .containsPattern("Finished stays</dt><dd>1</dd>")
                .containsPattern("Nights stayed</dt><dd>1</dd>");
    }

    private String finishedStay() throws Exception {
        String number = book(saraGuest, room101, today, 1);
        checkIn(number, room101);
        pay(number, "66");
        checkOut(number);
        assertThat(statusOf(number)).isEqualTo("CHECKED_OUT");
        return number;
    }

    private ResultActions review(SignedInUser who, String number, String rating, String comment) throws Exception {
        return as(
                who,
                post("/bookings/" + number + "/review").param("rating", rating).param("comment", comment));
    }
}
