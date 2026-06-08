package com.stackrivet.security.jwt;

import java.time.Duration;

/**
 * Strategy for tracking revoked JWTs by id ({@code jti}) so logout / forced sign-out
 * actually invalidates a still-unexpired token.
 * <p>
 * Default implementation is {@link com.stackrivet.security.jwt.NoopRevokedTokenStore}
 * (Strategy + Registry); when Redis is present a
 * {@link com.stackrivet.security.jwt.RedisRevokedTokenStore} replaces it.
 * <p>
 * Implementations must:
 * <ul>
 *   <li>Store entries with the original token TTL (so revocations expire automatically
 *       and the store does not grow unbounded).</li>
 *   <li>Return {@code false} from {@link #isRevoked} when in doubt (fail-open on
 *       infrastructure failure is acceptable for non-blocking auth — a downstream
 *       expired-token check still rejects the token; fail-closed would lock everyone
 *       out on Redis outage).</li>
 * </ul>
 */
public interface RevokedTokenStore {

    /**
     * Mark {@code jti} as revoked for at most {@code ttl}. After ttl expires, the
     * underlying JWT will fail its own {@code exp} check anyway, so the revocation
     * record can be safely dropped.
     */
    void revoke(String jti, Duration ttl);

    /** @return {@code true} when the token id is currently in the revocation set. */
    boolean isRevoked(String jti);
}
