package com.staybase.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.staybase.HotelTestBase;
import com.staybase.hotel.HotelRepository;
import com.staybase.payment.PaymentMethod;
import com.staybase.report.Report.Day;
import java.time.LocalDate;
import java.util.UUID;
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

    /** Everything happens today: a stay with orders and activities, a missed one, and work of an employee. */
    @Test
    void theBreakdownMatchesTheSampleWorkedOutByHand() throws Exception {
        String sara = book(saraGuest, room101, today, 2);
        book(omarGuest, room102, today.plusDays(1), 1);
        checkIn(sara, room101);
        jdbc.sql("UPDATE guest SET nationality = 'JO' WHERE id = ?")
                .param(saraGuest)
                .update();
        long tea = item("FOOD", "Tea", "1.5");
        long shirt = item("LAUNDRY", "Shirt", "2");
        order(sara, tea, 4);
        order(sara, shirt, 1);
        order(sara, tea, 9);
        jdbc.sql("UPDATE service_request SET status = 'CANCELLED' ORDER BY id DESC LIMIT 1")
                .update();
        jdbc.sql("INSERT INTO activity (kind, name_en, name_ar, price) VALUES ('TOUR', 'Tour', 'جولة', 12)")
                .update();
        activity(sara, today, 2, "BOOKED");
        activity(sara, today.plusDays(1), 1, "BOOKED");
        activity(sara, today, 1, "CANCELLED");
        jdbc.sql("INSERT INTO employee (user_id, first_name, last_name, hired_on) VALUES (?, 'Rami', 'Khoury', ?)")
                .params(reception.getId(), today)
                .update();
        jdbc.sql("INSERT INTO work_shift (employee_id, starts_at, ends_at) VALUES (?, ?, ?)")
                .params(
                        reception.getId(),
                        today.atTime(22, 0),
                        today.plusDays(1).atTime(5, 30))
                .update();
        jdbc.sql("INSERT INTO staff_task (employee_id, title, done_at) VALUES (?, 'Keys', UTC_TIMESTAMP(6))")
                .param(reception.getId())
                .update();
        for (int rating : new int[] {4, 5}) {
            jdbc.sql("INSERT INTO evaluation (employee_id, evaluated_on, rating) VALUES (?, ?, ?)")
                    .params(reception.getId(), today, rating)
                    .update();
        }

        Breakdown one = reports.between(today, today).breakdown();
        // One night 60, tea 6, shirt 2, tour 24.
        assertThat(one.shares())
                .extracting(share -> share.sales().stripTrailingZeros().toPlainString())
                .containsExactly("60", "6", "2", "24");
        assertThat(one.shares())
                .extracting(share -> share.percent().toPlainString())
                .containsExactly("65.2", "6.5", "2.2", "26.1");
        assertThat(one.best()).extracting(sold -> sold.names().en()).containsExactly("Tour", "Tea", "Shirt");
        assertThat(one.arrivals()).isEqualTo(1);
        assertThat(one.guests()).isEqualTo(2);
        assertThat(one.countries()).containsExactly(new Breakdown.Country("JO", 1));
        assertThat(one.work()).singleElement().satisfies(work -> {
            assertThat(work.shiftHours()).isEqualByComparingTo("7.5");
            assertThat(work.tasksDone()).isEqualTo(1);
            assertThat(work.rating()).isEqualByComparingTo("4.5");
        });

        Breakdown both = reports.between(today, today.plusDays(1)).breakdown();
        assertThat(both.rooms()).singleElement().satisfies(rooms -> {
            assertThat(rooms.nights()).isEqualTo(3);
            assertThat(rooms.sales()).isEqualByComparingTo("180");
            assertThat(rooms.average()).isEqualByComparingTo("60");
        });
        assertThat(both.sales()).isEqualByComparingTo("224");

        page(today, today)
                .andExpect(content().string(containsString("Jordan")))
                .andExpect(content().string(containsString("65.2%")))
                .andExpect(content().string(containsString("Rami Khoury")));
        mvc.perform(get("/manage/reports").with(user(manager)).param("lang", "ar"))
                .andExpect(content().string(containsString("الأردن")));
    }

    @Test
    void aPeriodWithoutStaysHasNoBreakdown() throws Exception {
        Breakdown none = reports.between(today, today).breakdown();
        assertThat(none.shares()).isEmpty();
        assertThat(none.rating()).isNull();
        page(today, today).andExpect(content().string(not(containsString("Where sales come from"))));
    }

    @Test
    void onlyTheManagerSeesReports() throws Exception {
        as(manager, get("/manage/reports")).andExpect(content().string(containsString("Day by day")));
        as(reception, get("/manage/reports")).andExpect(status().isForbidden());
        as(sara, get("/manage/reports")).andExpect(status().isForbidden());
    }

    private long item(String category, String name, String price) {
        jdbc.sql("INSERT INTO service_item (category, name_en, name_ar, price) VALUES (?, ?, 'صنف', ?)")
                .params(category, name, price)
                .update();
        return lastId("service_item");
    }

    private void order(String number, long item, int quantity) throws Exception {
        as(
                sara,
                post("/bookings/" + number + "/services")
                        .param("key", UUID.randomUUID().toString())
                        .param("quantities[" + item + "]", String.valueOf(quantity)));
    }

    private void activity(String number, LocalDate day, int people, String state) {
        jdbc.sql("""
                        INSERT IGNORE INTO activity_session (activity_id, starts_at, ends_at, capacity)
                        SELECT id, ?, ?, 10 FROM activity
                        """).params(day.atTime(9, 0), day.atTime(10, 0)).update();
        jdbc.sql("""
                        INSERT INTO activity_booking
                            (session_id, reservation_id, booking_key, people, unit_price, status, created_by)
                        SELECT s.id, r.id, UUID(), ?, 12, ?, r.created_by_user_id
                        FROM activity_session s JOIN reservation r ON r.booking_number = ?
                        WHERE s.starts_at = ?
                        """).params(people, state, number, day.atTime(9, 0)).update();
    }

    private ResultActions page(LocalDate from, LocalDate to) throws Exception {
        return as(manager, get("/manage/reports").param("from", from.toString()).param("to", to.toString()));
    }
}
