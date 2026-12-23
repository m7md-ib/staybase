package com.staybase.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.stringContainsInOrder;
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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** F7, F8 and seasonal prices (D2) through real HTTP handling and MySQL. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
class RoomIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    PriceService prices;

    private long typeId;

    @BeforeEach
    void oneTypeAndNoRooms() throws Exception {
        String database = jdbc.sql("SELECT DATABASE()").query(String.class).single();
        assertThat(database).as("these tests delete all rooms").endsWith("_test");
        for (String table : new String[] {
            "booking_email",
            "payment WHERE refunds_payment_id IS NOT NULL",
            "payment",
            "reservation_night",
            "reservation",
            "seasonal_rate",
            "room",
            "room_type"
        }) {
            jdbc.sql("DELETE FROM " + table).update();
        }
        manage(post("/manage/room-types").param("nameEn", "Double").param("nameAr", "مزدوجة"))
                .andExpect(redirectedUrl("/manage/room-types?saved"));
        typeId = jdbc.sql("SELECT id FROM room_type").query(Long.class).single();
    }

    @Test
    void managerAddsAndEditsARoom() throws Exception {
        addRoom("101", "60").andExpect(redirectedUrl("/manage/rooms?saved"));
        long id = roomId("101");
        assertThat(roomStatus(id)).isEqualTo("AVAILABLE");
        manage(get("/manage/rooms"))
                .andExpect(content().string(containsString("60.00 USD")))
                .andExpect(content().string(containsString("Double")));
        manage(get("/manage/rooms/" + id)).andExpect(content().string(containsString("value=\"60.00\"")));

        manage(room("/manage/rooms/" + id, "102", "75.5")).andExpect(redirectedUrl("/manage/rooms?saved"));
        assertThat(roomId("102")).isEqualTo(id);
        assertThat(jdbc.sql("SELECT price_per_night FROM room")
                        .query(BigDecimal.class)
                        .single())
                .isEqualByComparingTo("75.5");
    }

    @Test
    void roomNumberIsUniqueHoweverItIsTyped() throws Exception {
        addRoom("101a", "60");
        addRoom("١٠١A", "60").andExpect(content().string(containsString("already exists")));
        addRoom("102", "60");
        manage(room("/manage/rooms/" + roomId("102"), "101A", "60"))
                .andExpect(content().string(containsString("already exists")));
        assertThat(count("room")).isEqualTo(2);
    }

    @ParameterizedTest
    @CsvSource({
        "'', 60, up to 10 letters",
        "<b>1, 60, up to 10 letters",
        "101, 0, more than zero",
        "101, -5, more than zero",
        "101, 60.555, more decimals",
        "101, abc, Enter a valid value",
        "101, '', This field is required"
    })
    void invalidRoomIsExplained(String number, String price, String message) throws Exception {
        addRoom(number, price).andExpect(status().isOk()).andExpect(content().string(containsString(message)));
        assertThat(count("room")).isZero();
    }

    @Test
    void outOfServiceShowsOnTheBoardAndCanBeUndone() throws Exception {
        addRoom("101", "60");
        long id = roomId("101");
        setOutOfService(id, true).andExpect(redirectedUrl("/manage/rooms"));
        assertThat(roomStatus(id)).isEqualTo("OUT_OF_SERVICE");
        board().andExpect(content().string(containsString("Out of service: 1")));
        setOutOfService(id, false);
        assertThat(roomStatus(id)).isEqualTo("AVAILABLE");
        board().andExpect(content().string(containsString("Available: 1")));
    }

    @Test
    void occupiedRoomCannotBeTakenOutOfService() throws Exception {
        addRoom("101", "60");
        long id = roomId("101");
        setStatus("OCCUPIED");
        setOutOfService(id, true).andExpect(redirectedUrl("/manage/rooms?occupied"));
        assertThat(roomStatus(id)).isEqualTo("OCCUPIED");
    }

    @Test
    void returningToServiceNeverChangesAnotherState() throws Exception {
        addRoom("101", "60");
        setStatus("NEEDS_CLEANING");
        setOutOfService(roomId("101"), false);
        assertThat(roomStatus(roomId("101"))).isEqualTo("NEEDS_CLEANING");
    }

    @Test
    void statusCannotBeSetThroughTheRoomForm() throws Exception {
        manage(room("/manage/rooms/new", "101", "60").param("status", "OCCUPIED"));
        assertThat(roomStatus(roomId("101"))).isEqualTo("AVAILABLE");
    }

    @Test
    void boardListsRoomsInNaturalOrder() throws Exception {
        for (String number : new String[] {"101", "1001", "99"}) addRoom(number, "60");
        board().andExpect(content().string(stringContainsInOrder(">99</bdi>", ">101</bdi>", ">1001</bdi>")));
    }

    @Test
    void typeNamesAreUniqueAndFollowTheLanguage() throws Exception {
        manage(post("/manage/room-types").param("nameEn", "double").param("nameAr", "أخرى"))
                .andExpect(content().string(containsString("already exists")));
        manage(post("/manage/room-types/" + typeId).param("nameEn", "Twin").param("nameAr", "مزدوجة"))
                .andExpect(redirectedUrl("/manage/room-types?saved"));
        addRoom("101", "60");
        board().andExpect(content().string(containsString("Twin")));
        mvc.perform(get("/desk").with(user(signedIn(Role.RECEPTIONIST))).param("lang", "ar"))
                .andExpect(content().string(containsString("مزدوجة")))
                .andExpect(content().string(not(containsString("Twin"))));
    }

    @Test
    void seasonChangesThePriceUntilItIsDeleted() throws Exception {
        addRoom("101", "60");
        addSeason("2027-07-01", "2027-07-31", "20").andExpect(redirectedUrl("/manage/prices?saved"));
        // 30 June at 60, 1 July at 72, plus 10% tax
        checkPrice("2027-06-30", "2027-07-02")
                .andExpect(content().string(containsString("132.00 USD")))
                .andExpect(content().string(containsString("145.20 USD")));

        long season = jdbc.sql("SELECT id FROM seasonal_rate").query(Long.class).single();
        manage(get("/manage/prices/" + season))
                .andExpect(content().string(containsString("value=\"2027-07-01\"")))
                .andExpect(content().string(containsString("value=\"20\"")));
        manage(post("/manage/prices/" + season + "/delete")).andExpect(redirectedUrl("/manage/prices?deleted"));
        checkPrice("2027-06-30", "2027-07-02").andExpect(content().string(containsString("132.00 USD")));
        checkPrice("2027-06-30", "2027-07-02").andExpect(content().string(not(containsString("145.20 USD"))));
    }

    @Test
    void seasonsOfOneTypeCannotShareANight() throws Exception {
        addSeason("2027-07-01", "2027-07-31", "20");
        addSeason("2027-07-31", "2027-08-10", "30").andExpect(content().string(containsString("already includes")));
        addSeason("2027-08-01", "2027-08-10", "30").andExpect(redirectedUrl("/manage/prices?saved"));
        long first =
                jdbc.sql("SELECT MIN(id) FROM seasonal_rate").query(Long.class).single();
        // A season does not overlap itself, but it may not grow into the next one.
        manage(season("/manage/prices/" + first, "2027-07-02", "2027-07-31", "25"))
                .andExpect(redirectedUrl("/manage/prices?saved"));
        manage(season("/manage/prices/" + first, "2027-07-02", "2027-08-01", "25"))
                .andExpect(content().string(containsString("already includes")));
    }

    @Test
    void simultaneousOverlappingSeasonsLeaveOnlyOne() throws Exception {
        int managers = 5;
        var start = new CyclicBarrier(managers);
        try (var pool = Executors.newFixedThreadPool(managers)) {
            Callable<ResultActions> save = () -> {
                start.await();
                return addSeason("2027-07-01", "2027-07-31", "20");
            };
            for (var saved : pool.invokeAll(
                    IntStream.range(0, managers).mapToObj(i -> save).toList())) {
                saved.get();
            }
        }
        assertThat(count("seasonal_rate")).isOne();
    }

    @ParameterizedTest
    @CsvSource({
        "2027-07-10, 2027-07-01, 20, before the first night",
        "2027-07-01, 2027-07-10, -95, between -90 and 500",
        "not-a-date, 2027-07-10, 20, Enter a valid value"
    })
    void invalidSeasonIsExplained(String first, String last, String change, String message) throws Exception {
        addSeason(first, last, change).andExpect(content().string(containsString(message)));
        assertThat(count("seasonal_rate")).isZero();
    }

    @ParameterizedTest
    @CsvSource({"2027-07-01, 2027-07-01, must be after", "2027-07-01, 2027-12-01, longest stay"})
    void impossibleStayHasNoPrice(String checkIn, String checkOut, String message) throws Exception {
        addRoom("101", "60");
        checkPrice(checkIn, checkOut).andExpect(content().string(containsString(message)));
    }

    @Test
    void priceUsesOnlySeasonsOfTheRoomType() throws Exception {
        addRoom("101", "60");
        manage(post("/manage/room-types").param("nameEn", "Suite").param("nameAr", "جناح"));
        long suite = jdbc.sql("SELECT id FROM room_type WHERE name_en = 'Suite'")
                .query(Long.class)
                .single();
        addSeason("2027-07-01", "2027-07-31", "20");
        jdbc.sql("UPDATE seasonal_rate SET room_type_id = ?").param(suite).update();
        assertThat(prices.priceOf(roomId("101"), LocalDate.of(2027, 7, 1), LocalDate.of(2027, 7, 2))
                        .subtotal())
                .isEqualByComparingTo("60");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/manage/rooms", "/manage/rooms/new", "/manage/room-types", "/manage/prices"})
    void onlyTheManagerOpensOrChangesRoomsAndPrices(String page) throws Exception {
        manage(get(page)).andExpect(status().isOk());
        for (Role role : new Role[] {Role.GUEST, Role.RECEPTIONIST}) {
            mvc.perform(get(page).with(user(signedIn(role)))).andExpect(status().isForbidden());
            mvc.perform(post(page).with(user(signedIn(role))).with(csrf())).andExpect(status().isForbidden());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/manage/rooms/999999", "/manage/room-types/999999", "/manage/prices/999999"})
    void unknownRecordIsNotFound(String page) throws Exception {
        manage(get(page)).andExpect(status().isNotFound());
    }

    private ResultActions addRoom(String number, String price) throws Exception {
        return manage(room("/manage/rooms/new", number, price));
    }

    private MockHttpServletRequestBuilder room(String path, String number, String price) {
        return post(path)
                .param("roomNumber", number)
                .param("roomTypeId", String.valueOf(typeId))
                .param("floor", "1")
                .param("capacity", "2")
                .param("pricePerNight", price);
    }

    private ResultActions addSeason(String first, String last, String change) throws Exception {
        return manage(season("/manage/prices", first, last, change));
    }

    private MockHttpServletRequestBuilder season(String path, String first, String last, String change) {
        return post(path)
                .param("name", "Summer")
                .param("roomTypeId", String.valueOf(typeId))
                .param("firstNight", first)
                .param("lastNight", last)
                .param("changePercent", change);
    }

    private ResultActions checkPrice(String checkIn, String checkOut) throws Exception {
        return manage(get("/manage/prices/check")
                .param("roomId", String.valueOf(roomId("101")))
                .param("checkIn", checkIn)
                .param("checkOut", checkOut));
    }

    private ResultActions setOutOfService(long id, boolean value) throws Exception {
        return manage(post("/manage/rooms/" + id + "/out-of-service").param("value", String.valueOf(value)));
    }

    private ResultActions board() throws Exception {
        return mvc.perform(get("/desk").with(user(signedIn(Role.RECEPTIONIST))).param("lang", "en"));
    }

    private ResultActions manage(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(
                request.with(user(signedIn(Role.MANAGER))).with(csrf()).param("lang", "en"));
    }

    private static SignedInUser signedIn(Role role) {
        var account = new AppUser("staff@example.com", "+15550100009", "unused", role, "en");
        ReflectionTestUtils.setField(account, "id", 1L);
        return new SignedInUser(account);
    }

    private void setStatus(String status) {
        jdbc.sql("UPDATE room SET status = ?").param(status).update();
    }

    private String roomStatus(long id) {
        return jdbc.sql("SELECT status FROM room WHERE id = ?")
                .param(id)
                .query(String.class)
                .single();
    }

    private long roomId(String number) {
        return jdbc.sql("SELECT id FROM room WHERE room_number = ?")
                .param(number)
                .query(Long.class)
                .single();
    }

    private int count(String table) {
        return jdbc.sql("SELECT COUNT(*) FROM " + table).query(Integer.class).single();
    }
}
