package com.stackrivet.security.jwt;

import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Redis-backed JWT revocation list.
 * <p>
 * Each entry has the same TTL as the originating token, so the set never grows
 * unbounded — once the JWT is naturally expired its {@code exp} check rejects
 * it anyway and we no longer need the revocation marker.
 * <p>
 * Plain POJO; Spring wiring lives in {@link RevokedTokenStoreConfig}, which
 * registers this bean only when a {@link org.springframework.data.redis.connection.RedisConnectionFactory}
 * is present.
 */
public class RedisRevokedTokenStore implements RevokedTokenStore {

    static final String KEY_PREFIX = "stackrivet:jwt:revoked:";

    private final StringRedisTemplate redis;

    public RedisRevokedTokenStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void revoke(String jti, Duration ttl) {
        if (jti == null || jti.isEmpty()) return;
        long seconds = Math.max(ttl == null ? 0 : ttl.toSeconds(), 1L);
        redis.opsForValue().set(KEY_PREFIX + jti, "1", seconds, TimeUnit.SECONDS);
    }

    @Override
    public boolean isRevoked(String jti) {
        if (jti == null || jti.isEmpty()) return false;
        Boolean present = redis.hasKey(KEY_PREFIX + jti);
        return Boolean.TRUE.equals(present);
    }
}
