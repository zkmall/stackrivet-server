package com.stackrivet.security.jwt;

import java.time.Duration;

/**
 * Fallback {@link RevokedTokenStore} when no Redis-backed implementation is wired.
 * <p>
 * Logout still clears client-side state, but the unexpired token can technically
 * be replayed until its {@code exp} fires. Acceptable for dev / local profile;
 * production profiles must have Redis available so the Redis-backed bean wins.
 * <p>
 * This class is a plain POJO. The Spring wiring (and its
 * {@link org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean}
 * fallback rule) lives in {@link RevokedTokenStoreConfig}.
 */
public class NoopRevokedTokenStore implements RevokedTokenStore {

    @Override public void revoke(String jti, Duration ttl) { /* no-op */ }

    @Override public boolean isRevoked(String jti) { return false; }
}
