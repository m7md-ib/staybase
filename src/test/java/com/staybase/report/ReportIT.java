package com.staybase.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.staybase.HotelTestBase;
import com.staybase.hotel.HotelRepository;
import com.staybase.payment.PaymentMethod;
import com.staybase.report.Report.Day;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** F24, compared with figures worked out by hand. Two rooms at 60.00, 10% tax. */
class ReportIT extends HotelTestBase {

    @Autowired
    ReportService reports;

    @Autowired
    HotelRepository hotels;

    private LocalDate today;

    @BeforeEach
    void date() {
        today = hotels.get().today();
    }

    @AfterEach
    void hotelTime() {
        jdbc.sql("UPDATE hotel SET time_zone = 'UTC'").update();
    }

    @Test
    void figuresMatchTheSampleWorkedOutByHand() throws Exception {
        // Sara: room 101, tonight and tomorrow, 132.00. Omar: room 102, tomorrow only, 66.00.
        String sara = book(saraGuest, room101, today, 2);
        String omar = book(omarGuest, room102, today.plusDays(1), 1);
        String cancelled = book(omarGuest, room102, today.plusDays(2), 1);
        pay(sara, "132.00");
        pay(cancelled, "66.00");
        as(reception, post("/desk/bookings/" + cancelled + "/cancel"));
        as(reception, post("/desk/bookings/" + cancelled + "/refund"));
        pay(omar, "20.00");

        Report report = reports.between(today, today.plusDays(2));
        assertThat(report.days()).extracting(Day::bookings).containsExactly(2, 0, 0);
        assertThat(report.days()).extracting(Day::booked).containsExactly(1, 2, 0);
        assertThat(report.days().get(0).occupancy()).isEqualByComparingTo("50.0");
        assertThat(report.days().get(1).occupancy()).isEqualByComparingTo("100.0");
        assertThat(report.occupancy()).isEqualByComparingTo("50.0");
        assertThat(report.money().received()).isEqualByComparingTo("218.00");
        assertThat(report.money().net()).isEqualByComparingTo("152.00");
        assertThat(report.byMethod()).containsOnlyKeys(PaymentMethod.CASH);

        page(today, today.plusDays(2))
                .andExpect(content().string(containsString("152.00 USD")))
                .andExpect(content().string(containsString("3 of 6 room nights")))
                .andExpect(content().string(containsString("100.0%")));
    }

    @Test
    void unpaidMissedAndUnusedNightsAreNotOccupied() throws Exception {
        as(sara, stay(post("/bookings/new"), room101, today, 1));
        assertThat(reports.between(today, today).bookings()).isZero();
        assertThat(reports.between(today, today).bookedNights()).isZero();

        String early = book(omarGuest, room102, today, 3);
        checkIn(early, room102);
        pay(early, "198.00");
        checkOut(early);
        assertThat(statusOf(early)).isEqualTo("CHECKED_OUT");
        Report left = reports.between(today, today.plusDays(2));
        assertThat(left.bookedNights()).isZero();
        assertThat(left.bookings()).isEqualTo(1);
        assertThat(left.money().net()).isEqualByComparingTo("198.00");
    }

    @Test
    void daysAreHotelDaysNotUtcDays() throws Exception {
        String number = book(saraGuest, room101, today, 1);
        pay(number, "66.00");
        jdbc.sql("UPDATE hotel SET time_zone = 'Asia/Amman'").update();
        // 22:30 UTC on 10 March is 01:30 on 11 March in Amman (+03:00).
        for (String table : new String[] {"payment", "reservation", "room"}) {
            jdbc.sql("UPDATE " + table + " SET created_at = '2026-03-10 22:30:00'")
                    .update();
        }
        Report report = reports.between(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 11));
        assertThat(report.days()).extracting(Day::bookings).containsExactly(0, 1);
        assertThat(report.days()).extracting(Day::rooms).containsExactly(0, 2);
        assertThat(report.days().get(0).money().net()).isEqualByComparingTo("0");
        assertThat(report.days().get(1).money().net()).isEqualByComparingTo("66.00");
        assertThat(reports.between(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 10))
                        .occupancy())
                .isNull();
    }

    @Test
    void failedAndWaitingPaymentsAreNotRevenue() throws Exception {
        String number = book(saraGuest, room101, today, 1);
        pay(number, "66.00");
        for (String state : new String[] {"PENDING", "FAILED"}) {
            jdbc.sql("UPDATE payment SET status = ?").param(state).update();
            assertThat(reports.between(today, today).money().net()).isEqualByComparingTo("0");
        }
    }

    @Test
    void wrongPeriodsAreExplained() throws Exception {
        page(today, today.minusDays(1)).andExpect(content().string(containsString("must not be before")));
        page(today, today.plusDays(91)).andExpect(content().string(containsString("Day by day")));
        page(today, today.plusDays(92)).andExpect(content().string(containsString("at most 92 days")));
        page(LocalDate.of(1, 1, 1), LocalDate.of(1, 1, 2)).andExpect(content().string(containsString("Choose a year")));
        as(manager, get("/manage/reports").param("from", "").param("to", "x"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("This field is required")))
                .andExpect(content().string(not(containsString("Day by day"))));
    }

    @Test
    void onlyTheManagerSeesReports() throws Exception {
        as(manager, get("/manage/reports")).andExpect(content().string(containsString("Day by day")));
        as(reception, get("/manage/reports")).andExpect(status().isForbidden());
        as(sara, get("/manage/reports")).andExpect(status().isForbidden());
    }

    private ResultActions page(LocalDate from, LocalDate to) throws Exception {
        return as(manager, get("/manage/reports").param("from", from.toString()).param("to", to.toString()));
    }
}
