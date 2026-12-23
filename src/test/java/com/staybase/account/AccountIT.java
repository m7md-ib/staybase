package com.staybase.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.staybase.mail.Mailer;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Account rules F1 to F5, N9 and N10 through real HTTP handling and MySQL. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
class AccountIT {

    private static final String EMAIL = "guest@example.com";
    private static final String PHONE = "+15550100200";
    /** Generated for each run: no password is kept in the code. */
    private final String password = UUID.randomUUID().toString();

    private final String otherPassword = UUID.randomUUID().toString();

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    AccountService accounts;

    @MockitoBean
    Mailer mailer;

    @BeforeEach
    void emptyAccounts() {
        String database = jdbc.sql("SELECT DATABASE()").query(String.class).single();
        assertThat(database).as("these tests delete all accounts").endsWith("_test");
        for (String table : new String[] {
            "booking_email",
            "payment WHERE refunds_payment_id IS NOT NULL",
            "payment",
            "reservation_night",
            "reservation",
            "password_reset_token",
            "employee",
            "guest",
            "app_user"
        }) {
            jdbc.sql("DELETE FROM " + table).update();
        }
    }

    @Test
    void guestRegistersThenLogsInWithEmailOrPhone() throws Exception {
        register(EMAIL, PHONE).andExpect(redirectedUrl("/login?registered"));
        login(EMAIL, password).andExpect(redirectedUrl("/bookings"));
        login("001 555 010 0200", password).andExpect(redirectedUrl("/bookings"));
        assertThat(count("guest WHERE email = '" + EMAIL + "' AND user_id IS NOT NULL"))
                .isOne();
        assertThat(jdbc.sql("SELECT password_hash FROM app_user")
                        .query(String.class)
                        .single())
                .startsWith("$2")
                .doesNotContain(password);
    }

    @Test
    void emailAndPhoneCannotBeReused() throws Exception {
        register(EMAIL, PHONE);
        register("GUEST@example.com", "+15550100999").andExpect(content().string(containsString("Already used")));
        register("other@example.com", PHONE).andExpect(content().string(containsString("Already used")));
        assertThat(count("app_user")).isOne();
    }

    @Test
    void invalidRegistrationIsExplainedAndNeverEchoesThePassword() throws Exception {
        mvc.perform(post("/register")
                        .with(csrf())
                        .param("lang", "en")
                        .param("fullName", " ")
                        .param("email", "wrong")
                        .param("phone", "123")
                        .param("password", "short77")
                        .param("confirmation", "short77"))
                .andExpect(content().string(containsString("This field is required")))
                .andExpect(content().string(containsString("Enter a valid email")))
                .andExpect(content().string(containsString("with its country code")))
                .andExpect(content().string(containsString("at least 10 characters.</p>")))
                .andExpect(content().string(not(containsString("short77"))));
        assertThat(count("app_user")).isZero();
    }

    @Test
    void registrationCannotChooseARole() throws Exception {
        mvc.perform(registration(EMAIL, PHONE).param("role", "MANAGER"));
        assertThat(count("app_user WHERE role = 'GUEST'")).isOne();
    }

    @Test
    void fifthWrongPasswordLocksForFifteenMinutes() throws Exception {
        register(EMAIL, PHONE);
        for (int i = 0; i < 4; i++) {
            login(EMAIL, otherPassword).andExpect(redirectedUrl("/login?error"));
        }
        assertThat(count("app_user WHERE locked_until IS NOT NULL")).isZero();
        login(PHONE, otherPassword);
        login(EMAIL, password).andExpect(redirectedUrl("/login?error"));
        assertThat(jdbc.sql("SELECT TIMESTAMPDIFF(SECOND, UTC_TIMESTAMP(), locked_until) FROM app_user")
                        .query(Integer.class)
                        .single())
                .isBetween(880, 900);

        jdbc.sql("UPDATE app_user SET locked_until = UTC_TIMESTAMP() - INTERVAL 1 SECOND")
                .update();
        login(EMAIL, password).andExpect(redirectedUrl("/bookings"));
    }

    @Test
    void successfulLoginRestartsTheCount() throws Exception {
        register(EMAIL, PHONE);
        for (int i = 0; i < 4; i++) login(EMAIL, otherPassword);
        login(EMAIL, password);
        for (int i = 0; i < 4; i++) login(EMAIL, otherPassword);
        login(EMAIL, password).andExpect(redirectedUrl("/bookings"));
    }

    @Test
    void simultaneousWrongPasswordsAreAllCounted() throws Exception {
        register(EMAIL, PHONE);
        try (var pool = Executors.newFixedThreadPool(5)) {
            IntStream.range(0, 5).forEach(i -> pool.submit(() -> login(EMAIL, otherPassword)));
        }
        assertThat(count("app_user WHERE locked_until IS NOT NULL")).isOne();
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        register(EMAIL, PHONE);
        MockHttpSession session = session(login(EMAIL, password));
        mvc.perform(get("/bookings").session(session)).andExpect(status().isOk());
        mvc.perform(post("/logout").session(session).with(csrf())).andExpect(redirectedUrl("/login?logout"));
        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get("/bookings")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void resetLinkWorksOnceAndEndsOtherSessions() throws Exception {
        register(EMAIL, PHONE);
        MockHttpSession oldSession = session(login(EMAIL, password));
        requestReset(EMAIL);
        String token = emailedToken();
        assertThat(count("password_reset_token WHERE token_hash = UNHEX(SHA2('" + token + "', 256))"))
                .isOne();

        mvc.perform(get("/reset-password/new").param("token", token))
                .andExpect(content().string(containsString(token)));
        choosePassword(token, otherPassword).andExpect(redirectedUrl("/login?changed"));
        choosePassword(token, password).andExpect(content().string(containsString("not valid or has expired")));

        mvc.perform(get("/bookings").session(oldSession)).andExpect(redirectedUrl("/login?expired"));
        login(EMAIL, password).andExpect(redirectedUrl("/login?error"));
        login(EMAIL, otherPassword).andExpect(redirectedUrl("/bookings"));
    }

    @Test
    void expiredResetLinkIsRefused() throws Exception {
        register(EMAIL, PHONE);
        requestReset(EMAIL);
        String token = emailedToken();
        assertThat(jdbc.sql("SELECT TIMESTAMPDIFF(SECOND, UTC_TIMESTAMP(), expires_at) FROM password_reset_token")
                        .query(Integer.class)
                        .single())
                .isBetween(1780, 1800);
        jdbc.sql("UPDATE password_reset_token SET expires_at = UTC_TIMESTAMP() - INTERVAL 1 SECOND")
                .update();
        choosePassword(token, otherPassword).andExpect(content().string(containsString("not valid or has expired")));
        login(EMAIL, password).andExpect(redirectedUrl("/bookings"));
    }

    @Test
    void unknownEmailGetsTheSameAnswerAndNoMessage() throws Exception {
        requestReset("nobody@example.com");
        verify(mailer, after(500).never()).send(any(), any(), any());
    }

    @Test
    void repeatedResetRequestsSendOneMessage() throws Exception {
        register(EMAIL, PHONE);
        requestReset(EMAIL);
        emailedToken();
        requestReset(EMAIL);
        verify(mailer, after(500).times(1)).send(any(), any(), any());
    }

    @ParameterizedTest
    @CsvSource({
        "GUEST,/bookings,200", "GUEST,/desk,403", "GUEST,/manage/staff,403",
        "RECEPTIONIST,/bookings,403", "RECEPTIONIST,/desk,200", "RECEPTIONIST,/manage/staff,403",
        "MANAGER,/bookings,403", "MANAGER,/desk,403", "MANAGER,/manage/staff,200"
    })
    void eachRoleOpensOnlyItsOwnPages(Role role, String path, int expected) throws Exception {
        var account = new SignedInUser(new AppUser("a@example.com", PHONE, "x", role, "en")) {
            @Override
            public int hashCode() {
                return 1;
            }
        };
        mvc.perform(get(path).with(user(account))).andExpect(status().is(expected));
    }

    @Test
    void onlyAManagerCanAddStaff() throws Exception {
        for (String role : new String[] {"GUEST", "RECEPTIONIST"}) {
            mvc.perform(staffForm().with(user("x").roles(role))).andExpect(status().isForbidden());
        }
        assertThat(count("app_user")).isZero();
    }

    @Test
    void newReceptionistChoosesAPasswordAndCanBeSwitchedOff() throws Exception {
        MockHttpSession manager = managerSession();
        mvc.perform(staffForm().session(manager)).andExpect(redirectedUrl("/manage/staff?added"));
        choosePassword(emailedToken("desk@example.com"), otherPassword);
        MockHttpSession desk = session(login("desk@example.com", otherPassword).andExpect(redirectedUrl("/desk")));

        long id = jdbc.sql("SELECT id FROM app_user WHERE role = 'RECEPTIONIST'")
                .query(Long.class)
                .single();
        mvc.perform(post("/manage/staff/" + id + "/enabled")
                .session(manager)
                .with(csrf())
                .param("enabled", "false"));
        mvc.perform(get("/desk").session(desk)).andExpect(redirectedUrl("/login?expired"));
        login("desk@example.com", otherPassword).andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void managerCannotBeSwitchedOff() throws Exception {
        MockHttpSession manager = managerSession();
        long id = jdbc.sql("SELECT id FROM app_user").query(Long.class).single();
        mvc.perform(post("/manage/staff/" + id + "/enabled")
                        .session(manager)
                        .with(csrf())
                        .param("enabled", "false"))
                .andExpect(status().isNotFound());
    }

    @Test
    void firstManagerIsCreatedOnlyOnce() {
        assertThat(accounts.addFirstManager("one@example.com", "+15550100001")).isTrue();
        assertThat(accounts.addFirstManager("two@example.com", "+15550100002")).isFalse();
    }

    @Test
    void formsWithoutAValidTokenAreRefused() throws Exception {
        mvc.perform(post("/register").param("email", EMAIL)).andExpect(redirectedUrl("/login?expired"));
        assertThat(count("app_user")).isZero();
    }

    private MockHttpSession managerSession() throws Exception {
        accounts.addFirstManager("manager@example.com", "+15550100001");
        choosePassword(emailedToken("manager@example.com"), password);
        return session(login("manager@example.com", password).andExpect(redirectedUrl("/manage/staff")));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder staffForm() {
        return post("/manage/staff")
                .with(csrf())
                .param("firstName", "Test")
                .param("lastName", "Desk")
                .param("email", "desk@example.com")
                .param("phone", "+15550100003");
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder registration(
            String email, String phone) {
        return post("/register")
                .with(csrf())
                .param("lang", "en")
                .param("fullName", "Test Guest")
                .param("email", email)
                .param("phone", phone)
                .param("password", password)
                .param("confirmation", password);
    }

    private ResultActions register(String email, String phone) throws Exception {
        return mvc.perform(registration(email, phone));
    }

    private ResultActions login(String username, String secret) throws Exception {
        return mvc.perform(
                post("/login").with(csrf()).param("username", username).param("password", secret));
    }

    private void requestReset(String email) throws Exception {
        mvc.perform(post("/reset-password").with(csrf()).param("email", email))
                .andExpect(redirectedUrl("/reset-password?sent"));
    }

    private ResultActions choosePassword(String token, String secret) throws Exception {
        return mvc.perform(post("/reset-password/new")
                .with(csrf())
                .param("lang", "en")
                .param("token", token)
                .param("password", secret)
                .param("confirmation", secret));
    }

    private String emailedToken() {
        return emailedToken(EMAIL);
    }

    private String emailedToken(String address) {
        var text = ArgumentCaptor.forClass(String.class);
        verify(mailer, timeout(5000)).send(eq(address), any(), text.capture());
        return text.getValue().replaceAll("(?s).*token=([\\w-]+).*", "$1");
    }

    private static MockHttpSession session(ResultActions result) {
        return (MockHttpSession) result.andReturn().getRequest().getSession(false);
    }

    private int count(String from) {
        return jdbc.sql("SELECT COUNT(*) FROM " + from).query(Integer.class).single();
    }
}
