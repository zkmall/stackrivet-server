package com.stackrivet.app;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies Flyway successfully applies all migrations against the configured
 * datasource. Dormant by default — JUnit 5 skips the class unless
 * {@code -Dstackrivet.it.enabled=true} is passed.
 *
 * <p>The CI matrix passes the flag plus {@code -Dstackrivet.it.profile=ci-mysql}
 * or {@code …=ci-postgres} so the same class proves migration parity against
 * both databases. A developer's local run picks up {@code aliyun} by default
 * via {@link ProfilesFromSystemProperty}.
 *
 * <p><b>Side effect:</b> running this IT creates 11 sr_sys_* tables plus
 * flyway_schema_history in the target schema. Safe to re-run idempotently
 * because Flyway tracks applied versions.
 *
 * <p>Run:
 * <pre>
 * set -a; source .env; set +a
 * mvn -pl stackrivet-app test -Dtest=FlywayMigrationIT \
 *   -Dstackrivet.it.enabled=true \
 *   -Dstackrivet.it.profile=aliyun
 * </pre>
 *
 * Owned by openspec/changes/ci-cross-db-test-run/ (review §3.5 closure).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles(resolver = ProfilesFromSystemProperty.class)
@EnabledIfSystemProperty(named = "stackrivet.it.enabled", matches = "true")
class FlywayMigrationIT {

    @Autowired
    Flyway flyway;

    @Autowired
    DataSource dataSource;

    @Test
    void flyway_applies_at_least_one_migration() {
        MigrationInfo[] applied = flyway.info().applied();
        assertNotNull(applied, "Flyway.info().applied() must not be null");
        System.out.printf("[Flyway] %d migration(s) applied:%n", applied.length);
        for (MigrationInfo mi : applied) {
            System.out.printf("  V%-15s  %-40s  state=%s  type=%s  installedOn=%s%n",
                    mi.getVersion(), mi.getDescription(), mi.getState(), mi.getType(), mi.getInstalledOn());
        }
        assertTrue(applied.length >= 1, "Expected >= 1 applied migration after Flyway run");
    }

    @Test
    void sr_sys_tables_exist_after_migration() throws Exception {
        List<String> required = List.of(
                "sr_sys_user", "sr_sys_dept", "sr_sys_post", "sr_sys_role", "sr_sys_menu",
                "sr_sys_user_role", "sr_sys_role_menu", "sr_sys_user_post",
                "sr_sys_dict_type", "sr_sys_dict_item", "sr_sys_param"
        );
        List<String> found = new ArrayList<>();
        try (Connection c = dataSource.getConnection();
             // Vendor-neutral table lookup: `SHOW TABLES LIKE` is MySQL-only and
             // errors on PostgreSQL ("syntax error at or near LIKE").
             ResultSet rs = c.getMetaData().getTables(
                     c.getCatalog(), null, "sr_sys_%", new String[]{"TABLE"})) {
            while (rs.next()) {
                found.add(rs.getString("TABLE_NAME"));
            }
        }
        System.out.printf("[Schema] Found %d sr_sys_* tables: %s%n", found.size(), found);
        for (String expected : required) {
            assertTrue(found.contains(expected),
                    "Required table missing after migration: " + expected + " (found: " + found + ")");
        }
    }
}
