package com.staybase.guest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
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
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** F6: reception's guest records and the encrypted ID number. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
class GuestIT {

    private static final String PASSPORT = "TEST1234567";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    PersonalDataCipher cipher;

    @BeforeEach
    void noGuests() {
        String database = jdbc.sql("SELECT DATABASE()").query(String.class).single();
        assertThat(database).as("these tests delete all guests").endsWith("_test");
        for (String table : new String[] {
            "booking_email",
            "payment WHERE refunds_payment_id IS NOT NULL",
            "payment",
            "reservation_night",
            "reservation",
            "guest"
        }) {
            jdbc.sql("DELETE FROM " + table).update();
        }
    }

    @Test
    void idNumberIsEncryptedAndNeverShownWhole() throws Exception {
        save("/desk/guests/new", "PASSPORT", PASSPORT).andExpect(status().is3xxRedirection());
        byte[] stored = jdbc.sql("SELECT id_number_cipher FROM guest")
                .query((row, index) -> row.getBytes(1))
                .single();
        assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain(PASSPORT);
        assertThat(cipher.decrypt(stored)).isEqualTo(PASSPORT);
        assertThat(cipher.encrypt(PASSPORT)).isNotEqualTo(stored);
        stored[stored.length - 1] ^= 1;
        assertThatThrownBy(() -> cipher.decrypt(stored)).isInstanceOf(IllegalStateException.class);

        desk(get("/desk/guests/" + id()))
                .andExpect(content().string(containsString("567")))
                .andExpect(content().string(not(containsString(PASSPORT))));
    }

    @Test
    void emptyNumberKeepsTheStoredOne() throws Exception {
        save("/desk/guests/new", "PASSPORT", PASSPORT);
        save("/desk/guests/" + id(), "PASSPORT", "").andExpect(redirectedUrl("/desk/guests/" + id() + "?saved"));
        byte[] stored = jdbc.sql("SELECT id_number_cipher FROM guest")
                .query((row, index) -> row.getBytes(1))
                .single();
        assertThat(cipher.decrypt(stored)).isEqualTo(PASSPORT);
    }

    @ParameterizedTest
    @CsvSource({"PASSPORT, '', Enter the number", "'', AB1234, Choose the type", "PASSPORT, a, Enter 4 to 30"})
    void incompleteIdIsExplained(String type, String number, String message) throws Exception {
        save("/desk/guests/new", type, number)
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(message)));
        assertThat(jdbc.sql("SELECT COUNT(*) FROM guest").query(Integer.class).single())
                .isZero();
    }

    @ParameterizedTest
    @CsvSource({"hadd, true", "SARA@, true", "0100007, true", "%, false", "nobody, false"})
    void guestsAreFoundByNameEmailOrPhone(String text, boolean found) throws Exception {
        save("/desk/guests/new", "", "").andExpect(status().is3xxRedirection());
        var name = containsString("Sara Haddad");
        desk(get("/desk/guests").param("text", text)).andExpect(content().string(found ? name : not(name)));
    }

    @Test
    void onlyReceptionSeesGuestRecords() throws Exception {
        for (Role role : new Role[] {Role.GUEST, Role.MANAGER}) {
            mvc.perform(get("/desk/guests").with(user(signedIn(role)))).andExpect(status().isForbidden());
        }
    }

    private ResultActions save(String path, String type, String number) throws Exception {
        return desk(post(path)
                .param("fullName", "Sara Haddad")
                .param("email", "sara@example.com")
                .param("phone", "+15550100007")
                .param("idType", type)
                .param("idNumber", number));
    }

    private ResultActions desk(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(
                request.with(user(signedIn(Role.RECEPTIONIST))).with(csrf()).param("lang", "en"));
    }

    private static SignedInUser signedIn(Role role) {
        var account = new AppUser("staff@example.com", "+15550100009", "unused", role, "en");
        ReflectionTestUtils.setField(account, "id", 1L);
        return new SignedInUser(account);
    }

    private long id() {
        return jdbc.sql("SELECT id FROM guest").query(Long.class).single();
    }
}
