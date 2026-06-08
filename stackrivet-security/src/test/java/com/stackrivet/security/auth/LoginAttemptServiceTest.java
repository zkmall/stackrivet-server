package com.stackrivet.security.auth;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The brute-force contract: lock after N failures, clear on success, expire after the
 * window. The {@link Clock} is driven by the test so the time-windowed behaviour is deterministic.
 */
@DisplayName("LoginAttemptService · brute-force lockout")
class LoginAttemptServiceTest {

    private static LoginRateLimitProperties props(boolean enabled, int max, Duration lockout) {
        var p = new LoginRateLimitProperties();
        p.setEnabled(enabled);
        p.setMaxAttempts(max);
        p.setLockout(lockout);
        return p;
    }

    /** A clock the test can advance. */
    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-05-30T00:00:00Z");
        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        void advance(Duration d) { now = now.plus(d); }
    }

    @Test
    @DisplayName("locks after maxAttempts failures, not before")
    void locks_after_max() {
        var svc = new LoginAttemptService(props(true, 3, Duration.ofMinutes(15)), new MutableClock());
        svc.recordFailure("alice");
        svc.recordFailure("alice");
        assertThat(svc.isLocked("alice")).as("2 < 3").isFalse();
        svc.recordFailure("alice");
        assertThat(svc.isLocked("alice")).as("3 >= 3").isTrue();
    }

    @Test
    @DisplayName("a successful login clears the counter")
    void success_clears() {
        var svc = new LoginAttemptService(props(true, 3, Duration.ofMinutes(15)), new MutableClock());
        svc.recordFailure("alice");
        svc.recordFailure("alice");
        svc.recordFailure("alice");
        assertThat(svc.isLocked("alice")).isTrue();
        svc.recordSuccess("alice");
        assertThat(svc.isLocked("alice")).isFalse();
    }

    @Test
    @DisplayName("lockout expires after the window")
    void lockout_expires() {
        var clock = new MutableClock();
        var svc = new LoginAttemptService(props(true, 3, Duration.ofMinutes(15)), clock);
        svc.recordFailure("alice");
        svc.recordFailure("alice");
        svc.recordFailure("alice");
        assertThat(svc.isLocked("alice")).isTrue();
        clock.advance(Duration.ofMinutes(16));
        assertThat(svc.isLocked("alice")).as("lockout window elapsed").isFalse();
    }

    @Test
    @DisplayName("disabled → never locks")
    void disabled_never_locks() {
        var svc = new LoginAttemptService(props(false, 1, Duration.ofMinutes(15)), new MutableClock());
        svc.recordFailure("alice");
        svc.recordFailure("alice");
        assertThat(svc.isLocked("alice")).isFalse();
    }

    @Test
    @DisplayName("lockout is per-username — other users are unaffected")
    void per_user_isolation() {
        var svc = new LoginAttemptService(props(true, 2, Duration.ofMinutes(15)), new MutableClock());
        svc.recordFailure("alice");
        svc.recordFailure("alice");
        assertThat(svc.isLocked("alice")).isTrue();
        assertThat(svc.isLocked("bob")).isFalse();
    }
}
