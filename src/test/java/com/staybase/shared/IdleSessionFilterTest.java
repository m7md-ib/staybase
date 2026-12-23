package com.staybase.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

/** N11: only what a person does keeps a session alive. */
class IdleSessionFilterTest {

    private final MockHttpSession session = new MockHttpSession();

    @BeforeEach
    void fifteenMinutes() {
        session.setMaxInactiveInterval(15 * 60);
    }

    @Test
    void alertsAloneDoNotKeepASessionAlive() throws Exception {
        session.setAttribute(IdleSessionFilter.LAST_ACTIVITY, minutesAgo(14));
        assertThat(visit("/alerts")).isEqualTo(200);
        assertThat(session.isInvalid()).isFalse();

        session.setAttribute(IdleSessionFilter.LAST_ACTIVITY, minutesAgo(15));
        assertThat(visit("/alerts")).isEqualTo(401);
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void openingAPageStartsTheTimeAgain() throws Exception {
        session.setAttribute(IdleSessionFilter.LAST_ACTIVITY, minutesAgo(14));
        visit("/desk");
        assertThat((Long) session.getAttribute(IdleSessionFilter.LAST_ACTIVITY)).isGreaterThan(minutesAgo(1));
    }

    private int visit(String path) throws Exception {
        var request = new MockHttpServletRequest("GET", path);
        request.setServletPath(path);
        request.setSession(session);
        var response = new MockHttpServletResponse();
        new IdleSessionFilter().doFilter(request, response, new MockFilterChain());
        return response.getStatus();
    }

    private static long minutesAgo(int minutes) {
        return System.currentTimeMillis() - minutes * 60_000L;
    }
}
