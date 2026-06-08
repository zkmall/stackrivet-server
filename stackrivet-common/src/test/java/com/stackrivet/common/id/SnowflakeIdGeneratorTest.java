package com.stackrivet.common.id;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("SnowflakeIdGenerator · 32-char prefixed ids")
class SnowflakeIdGeneratorTest {

    private final IdGenerator gen = new SnowflakeIdGenerator();

    @Test
    @DisplayName("newId · 32 chars, prefix-leading")
    void length_and_prefix() {
        String id = gen.newId("D");
        assertThat(id).hasSize(32);
        assertThat(id).startsWith("D");
    }

    @Test
    @DisplayName("newId · 10k ids in tight loop are all unique")
    void uniqueness_at_scale() {
        Set<String> seen = new HashSet<>(10_000);
        for (int i = 0; i < 10_000; i++) {
            seen.add(gen.newId("X"));
        }
        assertThat(seen).hasSize(10_000);
    }

    @Test
    @DisplayName("newId · invalid prefix rejected")
    void invalid_prefix() {
        assertThatThrownBy(() -> gen.newId(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> gen.newId("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> gen.newId("AB")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> gen.newId(" ")).isInstanceOf(IllegalArgumentException.class);
    }
}
