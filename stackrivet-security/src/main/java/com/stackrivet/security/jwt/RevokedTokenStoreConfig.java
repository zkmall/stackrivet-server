package com.stackrivet.security.jwt;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Single source of truth for the {@link RevokedTokenStore} bean.
 * <p>
 * Resolution strategy uses {@link ObjectProvider} lazy lookup instead of class-level
 * {@code @Conditional*} matchers, because the latter are evaluated during
 * {@code ConfigurationClassPostProcessor} parsing — before Spring Boot has finished
 * auto-configuring {@link RedisConnectionFactory}. That timing trap is why the
 * first attempt at this config silently wired the Noop bean even when Redis was
 * fully available; using ObjectProvider defers the lookup until bean instantiation,
 * at which point the Redis factory really exists.
 */
@Configuration
public class RevokedTokenStoreConfig {

    private static final Logger log = LoggerFactory.getLogger(RevokedTokenStoreConfig.class);

    @Bean
    public RevokedTokenStore revokedTokenStore(
            ObjectProvider<RedisConnectionFactory> redisFactoryProvider,
            ObjectProvider<StringRedisTemplate> stringRedisTemplateProvider) {

        RedisConnectionFactory redisFactory = redisFactoryProvider.getIfAvailable();
        StringRedisTemplate redisTemplate = stringRedisTemplateProvider.getIfAvailable();

        if (redisFactory != null && redisTemplate != null) {
            log.info("Wiring RedisRevokedTokenStore (real JWT revocation list backed by Redis).");
            return new RedisRevokedTokenStore(redisTemplate);
        }
        log.warn("Wiring NoopRevokedTokenStore — JWT logout will NOT revoke tokens. " +
                "Acceptable for dev / test without Redis; production must run with " +
                "Spring Data Redis on the classpath.");
        return new NoopRevokedTokenStore();
    }
}
