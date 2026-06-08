package com.stackrivet.security.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Login brute-force guard config (security baseline). Bound from
 * {@code stackrivet.security.login-rate-limit.*}.
 */
@ConfigurationProperties(prefix = "stackrivet.security.login-rate-limit")
public class LoginRateLimitProperties {

    /** Master switch. On by default — failed logins are throttled out of the box. */
    private boolean enabled = true;

    /** Failures within the lockout window before the username is locked. */
    private int maxAttempts = 5;

    /** How long a username stays locked after hitting {@link #maxAttempts}. */
    private Duration lockout = Duration.ofMinutes(15);

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public int getMaxAttempts() { return maxAttempts; }
    public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }

    public Duration getLockout() { return lockout; }
    public void setLockout(Duration lockout) { this.lockout = lockout; }
}
