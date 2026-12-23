package com.staybase.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.staybase.HotelTestBase;
import com.staybase.payment.PaymentGateway.Result;
import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.ResultActions;

/** F19, F20 and F25: repeated, late, forged and simultaneous payment results. */
class PaymentIT extends HotelTestBase {

    private static final BigDecimal TOTAL = new BigDecimal("132.00");

    @MockitoSpyBean
    FakeGateway gateway;

    @Autowired
    RefundJob refunds;

    @Autowired
    ApplicationContext context;

    @Test
    void guestBooksPaysAndIsConfirmed() throws Exception {
        String page = bookOnline(room101);
        String number = number();
        assertThat(statusOf(number)).isEqualTo("PENDING_PAYMENT");
        assertThat(count("booking_email")).isZero();
        mvc.perform(get(URI.create(page))).andExpect(content().string(containsString("132.00 USD")));

        mvc.perform(post(URI.create(page)).param("card", "4242").with(csrf()))
                .andExpect(redirectedUrl("/bookings/" + number + "?paid"));
        assertThat(statusOf(number)).isEqualTo("CONFIRMED");
        assertThat(count("booking_email WHERE kind = 'CONFIRMED'")).isEqualTo(1);
        as(sara, get("/bookings/" + number + "?paid"))
                .andExpect(content().string(containsString("Payment received")))
                .andExpect(content().string(containsString("4242")))
                .andExpect(content().string(not(containsString("/pay\""))));
    }

    @Test
    void declinedCardCanBeTriedAgain() throws Exception {
        String page = bookOnline(room101);
        String number = number();
        mvc.perform(post(URI.create(page)).param("card", "0002").with(csrf()))
                .andExpect(redirectedUrl("/bookings/" + number + "?declined"));
        assertThat(statusOf(number)).isEqualTo("PENDING_PAYMENT");
        String again = pay(number);
        mvc.perform(post(URI.create(again)).param("card", "4242").with(csrf()));
        assertThat(statusOf(number)).isEqualTo("CONFIRMED");
    }

    @Test
    void aHeldRoomIsTakenForOthers() throws Exception {
        bookOnline(room101);
        tryToBook(omarGuest, room101, ARRIVAL, 1).andExpect(content().string(containsString("no longer free")));
    }

    @Test
    void anUnpaidHoldEndsAndFreesTheRoom() throws Exception {
        bookOnline(room101);
        String number = number();
        endHolds();
        assertThat(statusOf(number)).isEqualTo("PENDING_PAYMENT");
        jdbc.sql("UPDATE reservation SET hold_expires_at = UTC_TIMESTAMP(6) - INTERVAL 1 SECOND")
                .update();
        as(sara, post("/bookings/" + number + "/pay")).andExpect(redirectedUrl("/bookings/" + number));
        endHolds();
        assertThat(statusOf(number)).isEqualTo("EXPIRED");
        book(omarGuest, room101, ARRIVAL, 2);
    }

    @Test
    void paymentAfterTheHoldEndedIsRefundedOnce() throws Exception {
        bookOnline(room101);
        String number = number();
        String reference = lastReference();
        jdbc.sql("UPDATE reservation SET hold_expires_at = UTC_TIMESTAMP(6) - INTERVAL 1 SECOND")
                .update();
        endHolds();
        book(omarGuest, room101, ARRIVAL, 2);

        report(paid(reference)).andExpect(status().isOk());
        report(paid(reference)).andExpect(status().isOk());
        assertThat(statusOf(number)).isEqualTo("EXPIRED");
        assertThat(refunded("PENDING")).isEqualByComparingTo(TOTAL);
        refunds.sendWaiting();
        refunds.sendWaiting();
        assertThat(refunded("SUCCEEDED")).isEqualByComparingTo(TOTAL);
        verify(gateway, times(1)).refund(any(), eq(reference), any(), eq("USD"));
    }

    @Test
    void theSameResultManyTimesAtOnceCountsOnce() throws Exception {
        bookOnline(room101);
        String reference = lastReference();
        List<Integer> answers = atOnce(IntStream.range(0, 20)
                .<Callable<Integer>>mapToObj(i ->
                        () -> report(paid(reference)).andReturn().getResponse().getStatus())
                .toList());
        assertThat(answers).containsOnly(200);
        assertThat(count("booking_email WHERE kind = 'CONFIRMED'")).isEqualTo(1);
        assertThat(count("payment")).isEqualTo(1);
    }

    @Test
    void paymentAndEndOfHoldAtOnceNeverKeepMoneyWithoutARoom() throws Exception {
        for (int round = 0; round < 10; round++) {
            bookOnline(room101);
            String number = number();
            String reference = lastReference();
            jdbc.sql("UPDATE reservation SET hold_expires_at = UTC_TIMESTAMP(6) - INTERVAL 1 SECOND"
                            + " WHERE booking_number = ?")
                    .param(number)
                    .update();
            atOnce(List.<Callable<Object>>of(() -> report(paid(reference)), () -> {
                endHolds();
                return null;
            }));
            boolean confirmed = statusOf(number).equals("CONFIRMED");
            assertThat(statusOf(number)).isIn("CONFIRMED", "EXPIRED");
            assertThat(count("payment WHERE kind = 'REFUND' AND reservation_id = " + lastId("reservation")))
                    .isEqualTo(confirmed ? 0 : 1);
            empty();
            twoRoomsAndTwoGuests();
        }
    }

    @Test
    void payingInTwoTabsReturnsTheSecondPayment() throws Exception {
        bookOnline(room101);
        String first = lastReference();
        pay(number());
        String second = lastReference();
        report(paid(first));
        report(paid(second));
        assertThat(statusOf(number())).isEqualTo("CONFIRMED");
        assertThat(refunded("PENDING")).isEqualByComparingTo(TOTAL);
    }

    @Test
    void successAfterADeclineStillCounts() throws Exception {
        bookOnline(room101);
        String reference = lastReference();
        report(new Result(reference, false, TOTAL, "USD", null));
        report(paid(reference));
        report(new Result(reference, false, TOTAL, "USD", null));
        assertThat(statusOf(number())).isEqualTo("CONFIRMED");
        assertThat(count("payment WHERE status = 'SUCCEEDED'")).isEqualTo(1);
    }

    @Test
    void forgedWrongAndUnknownResultsAreRefused() throws Exception {
        bookOnline(room101);
        String reference = lastReference();
        String body = gateway.write(paid(reference));
        String signature = gateway.sign(body);
        send(body, "").andExpect(status().isUnauthorized());
        send(body.replace("4242", "4243"), signature).andExpect(status().isUnauthorized());
        report(new Result(reference, true, BigDecimal.ONE, "USD", "4242")).andExpect(status().is(422));
        report(new Result(reference, true, TOTAL, "JOD", "4242")).andExpect(status().is(422));
        report(paid("fake_unknown")).andExpect(status().isNotFound());
        assertThat(statusOf(number())).isEqualTo("PENDING_PAYMENT");
    }

    @Test
    void editedPaymentPageIsRefused() throws Exception {
        String page = bookOnline(room101);
        mvc.perform(get(URI.create(page.replace("amount=132.00", "amount=1.00"))))
                .andExpect(status().isNotFound());
        mvc.perform(get(URI.create(page.replaceAll("returnPath=[^&]*", "returnPath=//example.com"))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/fake-gateway").param("signature", "x")).andExpect(status().isNotFound());
    }

    @Test
    void cancellingInTimeRefundsTheCard() throws Exception {
        String number = paidBooking();
        as(sara, get("/bookings/" + number + "/cancel"))
                .andExpect(content().string(containsString("returns to the same card")));
        as(sara, post("/bookings/" + number + "/cancel"));
        assertThat(refunded("PENDING")).isEqualByComparingTo(TOTAL);
        as(sara, get("/bookings/" + number)).andExpect(content().string(containsString("On its way")));
        as(sara, post("/bookings/" + number + "/cancel"));
        assertThat(count("payment WHERE kind = 'REFUND'")).isEqualTo(1);
    }

    @Test
    void cancellingLateKeepsTheMoney() throws Exception {
        String number = paidBooking();
        jdbc.sql("UPDATE reservation SET check_in_date = UTC_DATE()").update();
        as(reception, post("/desk/bookings/" + number + "/cancel"))
                .andExpect(redirectedUrl("/desk/bookings/" + number + "?cancelled"));
        assertThat(count("payment WHERE kind = 'REFUND'")).isZero();
    }

    @Test
    void cancellingAnUnpaidBookingFreesTheRoomAndRefundsALatePayment() throws Exception {
        bookOnline(room101);
        String number = number();
        as(sara, post("/bookings/" + number + "/cancel"))
                .andExpect(redirectedUrl("/bookings/" + number + "?cancelled"));
        assertThat(count("booking_email")).isZero();
        book(omarGuest, room101, ARRIVAL, 2);
        report(paid(lastReference()));
        assertThat(refunded("PENDING")).isEqualByComparingTo(TOTAL);
    }

    @Test
    void providerOutageDelaysTheRefund() throws Exception {
        String number = paidBooking();
        as(sara, post("/bookings/" + number + "/cancel"));
        doThrow(new IllegalStateException("down")).when(gateway).refund(any(), any(), any(), any());
        refunds.sendWaiting();
        assertThat(refunded("PENDING")).isEqualByComparingTo(TOTAL);
        doReturn("fake_refund_1").when(gateway).refund(any(), any(), any(), any());
        refunds.sendWaiting();
        assertThat(refunded("SUCCEEDED")).isEqualByComparingTo(TOTAL);
    }

    @Test
    void changeRefundsOrCollectsTheDifference() throws Exception {
        String number = paidBooking();
        as(sara, stay(post("/bookings/" + number + "/change"), room101, ARRIVAL, 1));
        assertThat(refunded("PENDING")).isEqualByComparingTo("66.00");
        as(sara, stay(post("/bookings/" + number + "/change"), room101, ARRIVAL, 3));
        as(sara, get("/bookings/" + number)).andExpect(content().string(containsString("Pay 132.00 USD by card")));
        pay(number);
        report(paid(lastReference()));
        as(sara, get("/bookings/" + number)).andExpect(content().string(not(containsString("by card"))));
        // 198 paid in all: a cancellation returns the rest of both charges.
        as(sara, post("/bookings/" + number + "/cancel"));
        assertThat(refunded("PENDING")).isEqualByComparingTo("264.00");
        assertThat(count("payment WHERE kind = 'REFUND'")).isEqualTo(3);
    }

    @Test
    void deskPaymentIsRecordedOnceEvenIfSentTwice() throws Exception {
        String number = book(saraGuest, room101, ARRIVAL, 2);
        String key = UUID.randomUUID().toString();
        List<Integer> answers = atOnce(IntStream.range(0, 8)
                .<Callable<Integer>>mapToObj(i -> () -> deskPay(number, "100", "CASH", key)
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .toList());
        assertThat(answers).containsOnly(302);
        assertThat(count("payment")).isEqualTo(1);
        assertThat(count("payment WHERE recorded_by_user_id IS NOT NULL")).isEqualTo(1);
        as(reception, get("/desk/bookings/" + number)).andExpect(content().string(containsString("32.00 USD")));
    }

    @ParameterizedTest
    @CsvSource({
        "132.01, CASH, more than the balance",
        "0, CASH, more than zero",
        "-5, CASH, more than zero",
        "10.555, CASH, more decimals",
        "10, '', This field is required",
        "10, CARD_ONLINE, This field is required"
    })
    void wrongDeskPaymentIsExplained(String amount, String method, String message) throws Exception {
        String number = book(saraGuest, room101, ARRIVAL, 2);
        deskPay(number, amount, method, UUID.randomUUID().toString())
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(message)));
        assertThat(count("payment")).isZero();
    }

    @Test
    void deskMoneyIsReturnedAtTheDeskAndOnlineMoneyToTheCard() throws Exception {
        String number = book(saraGuest, room101, ARRIVAL, 2);
        deskPay(number, "32", "CASH", UUID.randomUUID().toString());
        pay(number);
        report(new Result(lastReference(), true, new BigDecimal("100.00"), "USD", "4242"));
        as(sara, post("/bookings/" + number + "/cancel"));
        assertThat(refunded("PENDING")).isEqualByComparingTo("100");
        as(sara, get("/bookings/" + number)).andExpect(content().string(containsString("give you back 32.00 USD")));
        as(reception, get("/desk/bookings/" + number)).andExpect(content().string(containsString("32.00 USD in cash")));
        as(reception, post("/desk/bookings/" + number + "/refund"));
        as(reception, post("/desk/bookings/" + number + "/refund"));
        assertThat(refunded("SUCCEEDED")).isEqualByComparingTo("32");
    }

    @Test
    void paymentsFollowTheRoles() throws Exception {
        bookOnline(room101);
        String number = number();
        as(omar, post("/bookings/" + number + "/pay")).andExpect(status().isNotFound());
        as(sara, post("/desk/bookings/" + number + "/pay")).andExpect(status().isForbidden());
        as(manager, post("/desk/bookings/" + number + "/refund")).andExpect(status().isForbidden());
        as(reception, get("/bookings/new")).andExpect(status().isForbidden());
        deskPay(number, "10", "CASH", UUID.randomUUID().toString())
                .andExpect(content().string(containsString("waiting for online payment")));
    }

    @Test
    void oneGuestCannotHoldTheWholeHotel() throws Exception {
        for (int i = 0; i < 3; i++) {
            as(sara, stay(post("/bookings/new"), room101, ARRIVAL.plusDays(5L * i), 1))
                    .andExpect(status().is3xxRedirection());
        }
        as(sara, stay(post("/bookings/new"), room102, ARRIVAL, 1))
                .andExpect(content().string(containsString("3 unpaid bookings")));
    }

    @Test
    void aVisitorContinuesBookingAfterLogin() throws Exception {
        jdbc.sql("UPDATE app_user SET password_hash = ?")
                .param(new BCryptPasswordEncoder(4).encode("trial"))
                .update();
        String page = "/bookings/new?checkIn=" + ARRIVAL + "&checkOut=" + ARRIVAL.plusDays(1) + "&guests=2";
        var session = (MockHttpSession) mvc.perform(get(URI.create(page)))
                .andExpect(status().is3xxRedirection())
                .andReturn()
                .getRequest()
                .getSession();
        mvc.perform(post("/login")
                        .session(session)
                        .with(csrf())
                        .param("username", "sara@example.com")
                        .param("password", "trial"))
                .andExpect(redirectedUrl(page));
    }

    private String paidBooking() throws Exception {
        bookOnline(room101);
        report(paid(lastReference())).andExpect(status().isOk());
        assertThat(statusOf(number())).isEqualTo("CONFIRMED");
        return number();
    }

    private String bookOnline(long room) throws Exception {
        String url = as(sara, stay(post("/bookings/new"), room, ARRIVAL, 2))
                .andReturn()
                .getResponse()
                .getRedirectedUrl();
        assertThat(url).startsWith("/fake-gateway?");
        return url;
    }

    private String pay(String number) throws Exception {
        String url = as(sara, post("/bookings/" + number + "/pay"))
                .andReturn()
                .getResponse()
                .getRedirectedUrl();
        assertThat(url).startsWith("/fake-gateway?");
        return url;
    }

    private ResultActions deskPay(String number, String amount, String method, String key) throws Exception {
        return as(
                reception,
                post("/desk/bookings/" + number + "/pay")
                        .param("amount", amount)
                        .param("method", method)
                        .param("key", key));
    }

    private Result paid(String reference) {
        BigDecimal amount = jdbc.sql("SELECT amount FROM payment WHERE provider_reference = ?")
                .param(reference)
                .query(BigDecimal.class)
                .optional()
                .orElse(TOTAL);
        return new Result(reference, true, amount, "USD", "4242");
    }

    private ResultActions report(Result result) throws Exception {
        String body = gateway.write(result);
        return send(body, gateway.sign(body));
    }

    @Test
    void hugePaymentMessageIsRefused() throws Exception {
        send("x".repeat(64 * 1024 + 1), "any").andExpect(status().is(413));
    }

    private ResultActions send(String body, String signature) throws Exception {
        return mvc.perform(post("/webhooks/payment")
                .contentType("application/json")
                .content(body)
                .header("Payment-Signature", signature));
    }

    private void endHolds() {
        ReflectionTestUtils.invokeMethod(context.getBean("holdExpiryJob"), "expireEndedHolds");
    }

    private String number() {
        return jdbc.sql("SELECT booking_number FROM reservation ORDER BY id DESC LIMIT 1")
                .query(String.class)
                .single();
    }

    private String lastReference() {
        return jdbc.sql("SELECT provider_reference FROM payment WHERE kind = 'CHARGE' ORDER BY id DESC LIMIT 1")
                .query(String.class)
                .single();
    }

    private BigDecimal refunded(String status) {
        return jdbc.sql("SELECT COALESCE(SUM(amount), 0) FROM payment WHERE kind = 'REFUND' AND status = ?")
                .param(status)
                .query(BigDecimal.class)
                .single();
    }
}
