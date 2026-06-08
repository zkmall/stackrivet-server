package com.stackrivet.security.auth;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory login brute-force guard (security baseline — the alternative to captcha that
 * the requirement explicitly permits). After {@code maxAttempts} failures within the lockout
 * window, a username is locked for {@code lockout}; a successful login clears the counter, so a
 * legitimate user is never inconvenienced by an earlier typo.
 *
 * <p>In-memory = single-node. For a multi-node deployment back it with Redis (mirroring
 * {@code RevokedTokenStore}); the public contract is unchanged. The {@link Clock} is injectable
 * so the time-windowed logic is unit-testable.
 */
@Service
@EnableConfigurationProperties(LoginRateLimitProperties.class)
public class LoginAttemptService {

    private record Attempts(int count, Instant lastFailureAt) {}

    private final ConcurrentHashMap<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final boolean enabled;
    private final int maxAttempts;
    private final Duration lockout;
    private final Clock clock;

    @Autowired
    public LoginAttemptService(LoginRateLimitProperties props) {
        this(props, Clock.systemUTC());
    }

    LoginAttemptService(LoginRateLimitProperties props, Clock clock) {
        this.enabled = props.isEnabled();
        this.maxAttempts = props.getMaxAttempts();
        this.lockout = props.getLockout();
        this.clock = clock;
    }

    /** @return true if this key is currently locked out (too many recent failures). */
    public boolean isLocked(String key) {
        if (!enabled || key == null) {
            return false;
        }
        Attempts a = attempts.get(key);
        return a != null && a.count() >= maxAttempts && withinLockout(a.lastFailureAt());
    }

    public void recordFailure(String key) {
        if (!enabled || key == null) {
            return;
        }
        attempts.compute(key, (k, prev) -> {
            int count = (prev != null && withinLockout(prev.lastFailureAt())) ? prev.count() + 1 : 1;
            return new Attempts(count, clock.instant());
        });
    }

    public void recordSuccess(String key) {
        if (key != null) {
            attempts.remove(key);
        }
    }

    private boolean withinLockout(Instant last) {
        return Duration.between(last, clock.instant()).compareTo(lockout) < 0;
    }
}
