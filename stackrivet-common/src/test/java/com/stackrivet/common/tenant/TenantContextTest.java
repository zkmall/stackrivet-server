package com.stackrivet.common.tenant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("TenantContext · ThreadLocal lifecycle (multitenancy spec §1)")
class TenantContextTest {

    @AfterEach
    void cleanSlot() {
        // Defence in depth: if a test forgot to clear, the next test sees a clean state.
        TenantContext.clear();
    }

    @Test
    @DisplayName("set + get round-trip")
    void set_then_get_returns_same_value() {
        TenantContext.set("tenant-a");
        assertThat(TenantContext.get()).isEqualTo("tenant-a");
        assertThat(TenantContext.required()).isEqualTo("tenant-a");
    }

    @Test
    @DisplayName("required() throws when no tenant is set")
    void required_throws_when_unset() {
        // No prior set on this thread.
        assertThatThrownBy(TenantContext::required)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TenantContext is not set");
    }

    @Test
    @DisplayName("get() returns null when no tenant is set")
    void get_returns_null_when_unset() {
        assertThat(TenantContext.get()).isNull();
    }

    @Test
    @DisplayName("clear() releases the slot")
    void clear_releases_slot() {
        TenantContext.set("tenant-a");
        TenantContext.clear();
        assertThat(TenantContext.get()).isNull();
        assertThatThrownBy(TenantContext::required)
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("set(null) is rejected to surface programming errors early")
    void set_null_is_rejected() {
        assertThatThrownBy(() -> TenantContext.set(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be non-blank");
        assertThatThrownBy(() -> TenantContext.set(""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TenantContext.set("   "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
