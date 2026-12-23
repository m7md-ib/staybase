package com.staybase.hotel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.staybase.HotelTestBase;
import java.time.LocalTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class HotelIT extends HotelTestBase {

    @Autowired
    HotelRepository hotels;

    private HotelForm before;

    @BeforeEach
    void remember() {
        before = HotelForm.of(hotels.get());
    }

    @AfterEach
    void restore() {
        empty();
        hotels.save(before);
    }

    @Test
    void managerSetsUpANewHotel() throws Exception {
        jdbc.sql("DELETE FROM hotel").update();
        as(manager, get("/")).andExpect(content().string(containsString("/manage/hotel")));
        as(manager, get("/manage/hotel")).andExpect(status().isOk());
        save("JOD", "16", "14:00", "Asia/Amman").andExpect(redirectedUrl("/manage/hotel?saved"));

        Hotel hotel = hotels.get();
        assertThat(hotel.name()).isEqualTo("Key Hotel");
        assertThat(hotel.moneyDigits()).isEqualTo(3);
        assertThat(hotel.taxRate()).isEqualByComparingTo("0.16");
        assertThat(hotel.checkInTime()).isEqualTo(LocalTime.of(14, 0));
        assertThat(hotel.timeZone().getId()).isEqualTo("Asia/Amman");
        as(manager, get("/manage/hotel")).andExpect(content().string(containsString("value=\"16.00\"")));
    }

    @Test
    void currencyIsFixedAfterTheFirstBookingAndTaxKeepsOldBookings() throws Exception {
        book(saraGuest, room101, ARRIVAL, 2);
        save("JOD", "10", "14:00", "UTC").andExpect(content().string(containsString("cannot change")));
        save("USD", "20", "14:00", "UTC").andExpect(redirectedUrl("/manage/hotel?saved"));
        assertThat(count("reservation WHERE tax_rate = 0.1")).isEqualTo(1);
    }

    @Test
    void wrongValuesAreRefused() throws Exception {
        save("XXX", "10", "14:00", "UTC").andExpect(content().string(containsString("required")));
        save("USD", "10", "14:00", "Mars/Base").andExpect(content().string(containsString("required")));
        save("USD", "100", "14:00", "UTC").andExpect(content().string(containsString("0 to 99.99")));
        save("USD", "10", "11:00", "UTC").andExpect(content().string(containsString("must not be later")));
        assertThat(hotels.get().name()).isEqualTo(before.getName());
    }

    @Test
    void onlyTheManagerChangesTheHotel() throws Exception {
        as(reception, get("/manage/hotel")).andExpect(status().isForbidden());
        as(sara, post("/manage/hotel")).andExpect(status().isForbidden());
    }

    private ResultActions save(String currency, String tax, String checkIn, String zone) throws Exception {
        return as(
                manager,
                post("/manage/hotel")
                        .param("name", "Key Hotel")
                        .param("location", "Main street")
                        .param("stars", "3")
                        .param("email", "hotel@example.com")
                        .param("phone", "+15550100100")
                        .param("checkInTime", checkIn)
                        .param("checkOutTime", "12:00")
                        .param("currency", currency)
                        .param("taxPercent", tax)
                        .param("timeZone", zone));
    }
}
