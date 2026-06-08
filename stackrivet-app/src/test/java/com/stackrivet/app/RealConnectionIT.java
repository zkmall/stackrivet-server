package com.stackrivet.app;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Real connection smoke test against the externally-provided Aliyun stack
 * (MySQL on 3306, Redis on 6379, database index 3).
 * <p>
 * <b>Disabled by default</b> so CI does not hit external services and so
 * fresh clones do not require credentials to compile.
 * <p>
 * Run manually (after exporting the STACKRIVET_* env vars from .env):
 * <pre>
 * set -a; source .env; set +a
 * STACKRIVET_PROFILE=aliyun mvn -pl stackrivet-app test -Dtest=RealConnectionIT \
 *   -Djunit.jupiter.conditions.deactivate=org.junit.jupiter.api.condition.DisabledCondition
 * </pre>
 * The <code>conditions.deactivate</code> flag tells JUnit 5 to ignore the
 * {@link Disabled} annotation just for this run, without editing the source.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.flyway.enabled=false",
                "spring.main.lazy-initialization=true"
        }
)
@ActiveProfiles("aliyun")
@Disabled("Hits real Aliyun MySQL + Redis; enable per-run with -Djunit.jupiter.conditions.deactivate=...DisabledCondition")
class RealConnectionIT {

    @Autowired
    DataSource dataSource;

    @Autowired
    StringRedisTemplate redisTemplate;

    @Autowired
    RedisConnectionFactory redisConnectionFactory;

    @Test
    void mysql_select_1_returns_1() throws Exception {
        try (Connection c = dataSource.getConnection();
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT 1 AS one, CURRENT_TIMESTAMP() AS now, VERSION() AS v")) {
            assertTrue(rs.next(), "SELECT 1 must return a row");
            int one = rs.getInt("one");
            String now = rs.getString("now");
            String version = rs.getString("v");
            System.out.printf("[MySQL] one=%d now=%s version=%s%n", one, now, version);
            assertEquals(1, one);
        }
    }

    @Test
    void redis_ping_returns_pong() {
        try (RedisConnection rc = redisConnectionFactory.getConnection()) {
            String pong = rc.ping();
            System.out.printf("[Redis] PING -> %s%n", pong);
            assertEquals("PONG", pong);
        }
    }

    @Test
    void redis_set_get_works() {
        String key = "stackrivet:smoketest:" + UUID.randomUUID();
        redisTemplate.opsForValue().set(key, "ok");
        String got = redisTemplate.opsForValue().get(key);
        System.out.printf("[Redis] SET/GET %s -> %s%n", key, got);
        assertEquals("ok", got);
        Boolean deleted = redisTemplate.delete(key);
        System.out.printf("[Redis] DEL %s -> %s%n", key, deleted);
    }
}
