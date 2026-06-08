package com.stackrivet.app;

import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.role.mapper.SysRoleMenuMapper;
import com.stackrivet.system.user.mapper.SysUserRoleMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Live-DB proof for the grant-batching N+1 fix (role/user list endpoints).
 *
 * <p>The new {@code selectGrantsByRoleIds} / {@code selectGrantsByUserIds} mapper queries
 * use a {@code WHERE ... IN (<foreach/>)} pattern that has no prior precedent in this
 * codebase, so the service unit tests (which mock the mappers) cannot prove the SQL is
 * valid. This IT executes the real queries against the configured database and asserts the
 * rows + grouping, on whichever dialect the {@code stackrivet.it.profile} selects
 * (MySQL 8.4 / PostgreSQL 18.4 in the CI matrix).
 *
 * <p>Read-only against the {@code V20260601_002__seed_admin} seed (super_admin role
 * {@code R000000001} is granted every menu; user {@code U000000001} holds that role); leaves
 * the database exactly as found. Dormant by default — same {@code stackrivet.it.enabled} gate
 * as the other ITs.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles(resolver = ProfilesFromSystemProperty.class)
@EnabledIfSystemProperty(named = "stackrivet.it.enabled", matches = "true")
class GrantBatchingIT {

    private static final String SUPER_ADMIN_ROLE = "R000000001";
    private static final String STANDARD_USER_ROLE = "R000000002";
    private static final String SEED_ADMIN_USER = "U000000001";

    @Autowired
    SysRoleMenuMapper roleMenuMapper;

    @Autowired
    SysUserRoleMapper userRoleMapper;

    @BeforeEach
    void setTenant() {
        TenantContext.set("default");
    }

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("selectGrantsByRoleIds: one IN-query returns role_id/menu_id rows, groupable per role")
    void roleGrantsBatch() {
        List<Map<String, Object>> rows =
                roleMenuMapper.selectGrantsByRoleIds(List.of(SUPER_ADMIN_ROLE, STANDARD_USER_ROLE));

        assertThat(rows).as("seed grants super_admin every menu").isNotEmpty();
        // The standard-user role has no grants in the seed, so the result contains only
        // super_admin rows — proves the IN-clause filters and the columns map on this dialect.
        Set<String> roleIds = rows.stream()
                .map(r -> (String) r.get("role_id"))
                .collect(Collectors.toSet());
        assertThat(roleIds).containsExactly(SUPER_ADMIN_ROLE);
        assertThat(rows).allSatisfy(r -> assertThat(r.get("menu_id")).isNotNull());
        assertThat(rows.size()).as("super_admin holds many menu grants").isGreaterThanOrEqualTo(10);
    }

    @Test
    @DisplayName("selectGrantsByUserIds: one IN-query returns user_id/role_id rows")
    void userGrantsBatch() {
        List<Map<String, Object>> rows =
                userRoleMapper.selectGrantsByUserIds(List.of(SEED_ADMIN_USER));

        assertThat(rows).isNotEmpty();
        assertThat(rows).anySatisfy(r -> {
            assertThat(r.get("user_id")).isEqualTo(SEED_ADMIN_USER);
            assertThat(r.get("role_id")).isEqualTo(SUPER_ADMIN_ROLE);
        });
    }
}
