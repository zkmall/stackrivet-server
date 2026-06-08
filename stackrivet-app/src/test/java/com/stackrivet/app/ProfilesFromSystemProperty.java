package com.stackrivet.app;

import org.springframework.test.context.ActiveProfilesResolver;

/**
 * Reads the active profile for the integration test suite from the
 * {@code stackrivet.it.profile} system property at test-class load time.
 *
 * <p>Used in conjunction with the {@code stackrivet.it.enabled} JUnit
 * condition: the CI matrix passes both system properties at once, e.g.
 * {@code -Dstackrivet.it.enabled=true -Dstackrivet.it.profile=ci-mysql}.
 *
 * <p>Falls back to {@code "aliyun"} when the system property is unset so
 * a developer can still run {@code mvn -Dstackrivet.it.enabled=true test}
 * locally against the aliyun-shaped {@code .env} without remembering the
 * second flag.
 *
 * <p>Replaces hard-coded {@code @ActiveProfiles("aliyun")} on
 * {@link AuthFlowIT} and {@link FlywayMigrationIT}, so the same two IT
 * classes can target MySQL 8.4 (ci-mysql), PostgreSQL 18.4 (ci-postgres),
 * or the developer's local aliyun-shaped datasource without recompiling.
 * Owned by {@code openspec/changes/ci-cross-db-test-run/}.
 */
public class ProfilesFromSystemProperty implements ActiveProfilesResolver {

    /** System property the CI workflow sets; absent → default. */
    static final String PROPERTY = "stackrivet.it.profile";

    /** Default profile for manual local runs against a developer's .env. */
    static final String DEFAULT_PROFILE = "aliyun";

    @Override
    public String[] resolve(Class<?> testClass) {
        String prop = System.getProperty(PROPERTY);
        if (prop == null || prop.isBlank()) {
            return new String[] { DEFAULT_PROFILE };
        }
        return new String[] { prop.trim() };
    }
}
