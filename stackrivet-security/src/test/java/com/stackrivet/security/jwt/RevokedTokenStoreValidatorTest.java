package com.stackrivet.security.jwt;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("RevokedTokenStoreValidator · production fail-fast + connectivity probe")
class RevokedTokenStoreValidatorTest {

    private static Environment profiles(String... active) {
        Environment env = mock(Environment.class);
        when(env.getActiveProfiles()).thenReturn(active);
        return env;
    }

    @Test
    @DisplayName("production + no-op store → refuses to start")
    void prodNoop_throws() {
        var validator = new RevokedTokenStoreValidator(new NoopRevokedTokenStore(), profiles("aliyun"));
        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no-op");
    }

    @Test
    @DisplayName("production + real store whose backend is unreachable → refuses to start")
    void prodUnreachable_throws() {
        RevokedTokenStore store = mock(RevokedTokenStore.class);
        when(store.isRevoked(any())).thenThrow(new RuntimeException("Unable to connect to Redis"));
        var validator = new RevokedTokenStoreValidator(store, profiles("aliyun"));
        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("unreachable");
    }

    @Test
    @DisplayName("production + real store that is reachable → starts (and was probed)")
    void prodReachable_ok() {
        RevokedTokenStore store = mock(RevokedTokenStore.class);
        when(store.isRevoked(any())).thenReturn(false);
        var validator = new RevokedTokenStoreValidator(store, profiles("aliyun"));
        assertThatCode(validator::validate).doesNotThrowAnyException();
        verify(store).isRevoked(any());
    }

    @Test
    @DisplayName("dev + real store with unreachable backend → no probe, starts")
    void devUnreachable_noProbe() {
        RevokedTokenStore store = mock(RevokedTokenStore.class);
        var validator = new RevokedTokenStoreValidator(store, profiles("dev"));
        assertThatCode(validator::validate).doesNotThrowAnyException();
        verify(store, never()).isRevoked(any());
    }

    @Test
    @DisplayName("dev + no-op store → starts (warn only)")
    void devNoop_ok() {
        var validator = new RevokedTokenStoreValidator(new NoopRevokedTokenStore(), profiles("dev"));
        assertThatCode(validator::validate).doesNotThrowAnyException();
    }
}
