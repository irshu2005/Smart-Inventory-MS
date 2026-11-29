package com.smartinventory.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CorsOriginsTest {

    @Test
    void parsesCommaSeparatedOrigins() {
        assertThat(CorsOrigins.parse(" http://localhost:5173, https://inventory.example "))
                .containsExactly("http://localhost:5173", "https://inventory.example");
    }

    @Test
    void blankValueAllowsNoOrigins() {
        assertThat(CorsOrigins.parse("  ")).isEmpty();
    }

    @Test
    void rejectsWildcardOrigins() {
        assertThatThrownBy(() -> CorsOrigins.parse("*"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> CorsOrigins.parse("http://localhost:*"))
                .isInstanceOf(IllegalStateException.class);
    }
}
