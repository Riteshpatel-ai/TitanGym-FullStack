package com.titangym.ecommerce.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthPropertiesTest {

    @Test
    void sameSiteNoneRequiresSecureCookie() {
        assertThatThrownBy(() -> new AuthProperties(Duration.ofMinutes(15), Duration.ofDays(30), false, "None", Duration.ofSeconds(20)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void unknownSameSiteValueIsRejected() {
        assertThatThrownBy(() -> new AuthProperties(Duration.ofMinutes(15), Duration.ofDays(30), true, "Sometimes", Duration.ofSeconds(20)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void nonPositiveTtlIsRejected() {
        assertThatThrownBy(() -> new AuthProperties(Duration.ZERO, Duration.ofDays(30), true, "Lax", Duration.ofSeconds(20)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void negativeReuseGraceIsRejected() {
        assertThatThrownBy(() -> new AuthProperties(Duration.ofMinutes(15), Duration.ofDays(30), true, "Lax",
                Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void validSettingsAreAccepted() {
        assertThatCode(() -> new AuthProperties(Duration.ofMinutes(15), Duration.ofDays(30), true, "None", Duration.ofSeconds(20)))
                .doesNotThrowAnyException();
        assertThatCode(() -> new AuthProperties(Duration.ofMinutes(15), Duration.ofDays(30), false, "lax", Duration.ofSeconds(20)))
                .doesNotThrowAnyException();
    }
}
