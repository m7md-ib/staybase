package com.staybase.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;

import com.staybase.hotel.HomeController;
import com.staybase.hotel.Hotel;
import com.staybase.hotel.HotelRepository;
import java.io.IOException;
import java.time.LocalTime;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(HomeController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(LanguageConfig.class)
class LanguageTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    HotelRepository hotels;

    @BeforeEach
    void hotel() {
        when(hotels.find())
                .thenReturn(Optional.of(new Hotel(
                        "StayBase",
                        "Address",
                        4,
                        "hotel@example.com",
                        "+15550100100",
                        LocalTime.of(14, 0),
                        LocalTime.NOON,
                        java.util.Currency.getInstance("USD"),
                        java.math.BigDecimal.ZERO,
                        java.time.ZoneOffset.UTC)));
    }

    @Test
    void arabicIsTheDefaultEvenForAnEnglishBrowser() throws Exception {
        mvc.perform(get("/").header("Accept-Language", "en"))
                .andExpect(content().string(containsString("dir=\"rtl\"")))
                .andExpect(content().string(containsString("أهلاً بك")));
    }

    @Test
    void englishIsLeftToRightAndRemembered() throws Exception {
        mvc.perform(get("/").param("lang", "en"))
                .andExpect(content().string(containsString("dir=\"ltr\"")))
                .andExpect(cookie().value("staybase-lang", "en"));
    }

    @Test
    void arabicPagesDoNotMixDigitStyles() throws Exception {
        mvc.perform(get("/").param("lang", "ar")).andExpect(content().string(containsString("4 من 5")));
        mvc.perform(get("/")).andExpect(content().string(containsString("4 من 5")));
    }

    @Test
    void unsupportedLanguageIsIgnored() throws Exception {
        mvc.perform(get("/").param("lang", "fr"))
                .andExpect(content().string(containsString("dir=\"rtl\"")))
                .andExpect(cookie().doesNotExist("staybase-lang"));
    }

    @Test
    void bothLanguagesHaveTheSameMessages() throws IOException {
        assertThat(keys("messages_en.properties")).isEqualTo(keys("messages.properties"));
    }

    private static Set<Object> keys(String file) throws IOException {
        Properties properties = PropertiesLoaderUtils.loadProperties(new ClassPathResource(file));
        return properties.keySet();
    }
}
