package com.staybase.roomservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.decoder.Decoder;
import com.staybase.HotelTestBase;
import com.staybase.account.SignedInUser;
import com.staybase.hotel.HotelRepository;
import com.staybase.shared.StayBaseProperties;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** The kitchen's orders with allergies, the public menu, and the QR code of each dish. */
class KitchenAndMenuIT extends HotelTestBase {

    @Autowired
    HotelRepository hotels;

    @Autowired
    StayBaseProperties properties;

    private long soup;
    private long cleaning;
    private String number;

    @BeforeEach
    void saraIsInHerRoom() throws Exception {
        soup = item("FOOD", "Soup", "شوربة", "4");
        cleaning = item("CLEANING", "Room cleaning", "تنظيف الغرفة", "0");
        number = book(saraGuest, room101, hotels.get().today(), 2);
        checkIn(number, room101);
    }

    @Test
    void theKitchenSeesFoodWithAllergiesAndFinishesOnlyTheFood() throws Exception {
        as(sara, post("/profile").param("nationality", "").param("diet", "").param("allergies", "Peanuts"));
        order(soup, cleaning);
        assertThat(count("service_request")).isEqualTo(2);
        as(reception, get("/desk/kitchen"))
                .andExpect(content().string(containsString("Soup")))
                .andExpect(content().string(containsString("Peanuts")))
                .andExpect(content().string(not(containsString("Room cleaning"))))
                .andExpect(content().string(not(containsString("Sara Haddad"))));

        as(reception, post("/desk/kitchen/" + food() + "/status").param("status", "COMPLETED"))
                .andExpect(redirectedUrl("/desk/kitchen"));
        as(reception, get("/desk/kitchen")).andExpect(content().string(containsString("Nothing to prepare")));
        assertThat(count("service_request WHERE status = 'RECEIVED'")).isEqualTo(1);
        as(reception, get("/desk/requests")).andExpect(content().string(containsString("Room cleaning")));
    }

    @Test
    void onlyReceptionOpensTheKitchen() throws Exception {
        for (SignedInUser other : List.of(sara, manager)) {
            as(other, get("/desk/kitchen")).andExpect(status().isForbidden());
            as(other, post("/desk/kitchen/1/status").param("status", "COMPLETED"))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void everyDishHasAPageForEveryone() throws Exception {
        as(
                        manager,
                        post("/manage/services/" + soup)
                                .param("category", "FOOD")
                                .param("nameEn", "Soup")
                                .param("nameAr", "شوربة")
                                .param("detailsEn", "Lentils and <b>celery</b>")
                                .param("price", "4"))
                .andExpect(redirectedUrl("/manage/services?saved"));
        mvc.perform(get("/menu/" + soup).param("lang", "en"))
                .andExpect(content().string(containsString("Lentils and &lt;b&gt;celery&lt;/b&gt;")))
                .andExpect(content().string(containsString("4.00 USD")))
                .andExpect(content().string(containsString("Log in to order")));
        mvc.perform(get("/menu").param("lang", "ar"))
                .andExpect(content().string(containsString("شوربة")))
                .andExpect(content().string(not(containsString("تنظيف"))));
        as(sara, get("/menu/" + soup))
                .andExpect(content().string(containsString("/bookings/" + number + "/services#item-" + soup)));
        as(omar, get("/menu/" + soup)).andExpect(content().string(not(containsString("#item-"))));

        as(manager, post("/manage/services/" + soup + "/active").param("value", "false"));
        for (long gone : new long[] {soup, cleaning, 0}) {
            mvc.perform(get("/menu/" + gone)).andExpect(status().isNotFound());
            mvc.perform(get("/menu/" + gone + "/qr")).andExpect(status().isNotFound());
        }
    }

    /** Read back from the picture itself, as a phone would. */
    @Test
    void theCodeOpensThePageOfItsDish() throws Exception {
        String svg = mvc.perform(get("/menu/" + soup + "/qr"))
                .andExpect(content().contentTypeCompatibleWith("image/svg+xml"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(read(svg)).isEqualTo(properties.baseUrl() + "/menu/" + soup);
        as(manager, get("/manage/services/codes"))
                .andExpect(content().string(containsString("/menu/" + soup + "/qr")))
                .andExpect(content().string(containsString("open only on this computer")));
        as(reception, get("/manage/services/codes")).andExpect(status().isForbidden());
    }

    private static String read(String svg) throws Exception {
        var size = Pattern.compile("viewBox=\"0 0 (\\d+)").matcher(svg);
        assertThat(size.find()).isTrue();
        int border = 4;
        var dots = new BitMatrix(Integer.parseInt(size.group(1)) - 2 * border);
        var dot = Pattern.compile("M(\\d+) (\\d+)h1").matcher(svg);
        while (dot.find()) {
            dots.set(Integer.parseInt(dot.group(1)) - border, Integer.parseInt(dot.group(2)) - border);
        }
        return new Decoder().decode(dots).getText();
    }

    private void order(long... items) throws Exception {
        var request = post("/bookings/" + number + "/services")
                .param("key", UUID.randomUUID().toString());
        for (long item : items) {
            request.param("quantities[" + item + "]", "1");
        }
        as(sara, request).andExpect(redirectedUrl("/bookings/" + number + "/services?sent"));
    }

    private long food() {
        return jdbc.sql("SELECT service_request_id FROM service_request_item WHERE service_item_id = ?")
                .param(soup)
                .query(Long.class)
                .single();
    }

    private long item(String category, String nameEn, String nameAr, String price) {
        jdbc.sql("INSERT INTO service_item (category, name_en, name_ar, price) VALUES (?, ?, ?, ?)")
                .params(category, nameEn, nameAr, price)
                .update();
        return lastId("service_item");
    }
}
