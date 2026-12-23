package com.staybase.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RequestLimiterTest {

    @Test
    void limitsEachAddressUntilTheNextMinute() {
        var limiter = new RequestLimiter(2);
        assertThat(limiter.allow("a", 0)).isTrue();
        assertThat(limiter.allow("a", 1)).isTrue();
        assertThat(limiter.allow("a", 2)).isFalse();
        assertThat(limiter.allow("b", 2)).isTrue();
        assertThat(limiter.allow("a", 60_000)).isTrue();
    }
}
