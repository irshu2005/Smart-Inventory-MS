package com.smartinventory.identity.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryRateLimiterTest {

    @Test
    void randomKeysCannotGrowTheLimiterPastItsMaximum() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter(2);
        assertThat(limiter.allow("first", 1, Duration.ofMinutes(1))).isTrue();
        assertThat(limiter.allow("second", 1, Duration.ofMinutes(1))).isTrue();
        for (int index = 0; index < 100; index++) {
            assertThat(limiter.allow("random-" + index, 1, Duration.ofMinutes(1))).isFalse();
        }
        assertThat(limiter.size()).isEqualTo(2);
        assertThat(limiter.allow("first", 1, Duration.ofMinutes(1))).isFalse();
        assertThat(limiter.size()).isEqualTo(2);
    }
}
