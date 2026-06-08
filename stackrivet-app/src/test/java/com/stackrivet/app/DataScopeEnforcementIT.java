package com.stackrivet.app;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.stackrivet.common.datascope.DataScope;
import com.stackrivet.common.datascope.DataScopeContext;
import com.stackrivet.common.datascope.DataScopePrincipal;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.user.entity.SysUserEntity;
import com.stackrivet.system.user.mapper.SysUserMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reversible adversarial proof for {@code add-data-scope-enforcement} (ADR-0005). The
 * automated, CI-runnable replacement for "eyeball a dept-scoped list". Sibling of
 * {@link CrossTenantIsolationIT} — same strategy, same gate.
 *
 * <p>Setup/teardown use <b>raw JDBC</b> so the fixture is independent of the very
 * interceptor under test; the assertions go through {@link SysUserMapper} so the
 * {@code DataPermissionInterceptor} predicate is exercised exactly as production traffic
 * exercises it. A three-node dept tree (root → child, plus an unrelated other) and four
 * probe users let every scope be checked against rows it must and must not see:
 *
 * <ul>
 *   <li>{@code dept} → only the caller's own department;</li>
 *   <li>{@code dept_tree} → the department and its descendants (resolved live over
 *       {@code sr_sys_dept.parent_id}), but not an unrelated branch;</li>
 *   <li>{@code self} → only rows the caller created;</li>
 *   <li>{@code all} → every probe;</li>
 *   <li>{@code dept} with a null department → nothing (fail-closed, not fail-open).</li>
 * </ul>
 *
 * Dormant by default ({@code stackrivet.it.enabled}); runs in the cross-db CI matrix
 * against MySQL 8.4 + PostgreSQL 18.4, so the predicate SQL is proven portable.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles(resolver = ProfilesFromSystemProperty.class)
@EnabledIfSystemProperty(named = "stackrivet.it.enabled", matches = "true")
class DataScopeEnforcementIT {

    private static final String TENANT = "default";

    // Probe dept tree:  ROOT ─ CHILD ;  OTHER (separate branch)
    private static final String D_ROOT = "DDSIT_ROOT";
    private static final String D_CHILD = "DDSIT_CHILD";
    private static final String D_OTHER = "DDSIT_OTHER";

    // Probe users.  *_MINE shares ROOT's dept AND is created_by ROOT (for the self test).
    private static final String U_ROOT = "UDSIT_ROOT";
    private static final String U_MINE = "UDSIT_MINE";
    private static final String U_CHILD = "UDSIT_CHILD";
    private static final String U_OTHER = "UDSIT_OTHER";

    @Autowired DataSource dataSource;
    @Autowired SysUserMapper userMapper;

    @BeforeEach
    void seed() throws Exception {
        cleanup(); // defensive: clear residue from a previously-crashed run
        try (Connection c = dataSource.getConnection()) {
            insertDept(c, D_ROOT, null, "DS-IT root");
            insertDept(c, D_CHILD, D_ROOT, "DS-IT child");
            insertDept(c, D_OTHER, null, "DS-IT other");
            insertUser(c, U_ROOT, D_ROOT, U_ROOT);   // created by itself
            insertUser(c, U_MINE, D_ROOT, U_ROOT);   // same dept as ROOT, created by ROOT
            insertUser(c, U_CHILD, D_CHILD, U_CHILD);
            insertUser(c, U_OTHER, D_OTHER, U_OTHER);
        }
    }

    @AfterEach
    void teardown() throws Exception {
        cleanup();
        TenantContext.clear();
        DataScopeContext.clear();
    }

    @Test
    @DisplayName("dept → caller sees only its own department's users")
    void dept_sees_only_own_department() {
        assertThat(visibleProbes(new DataScopePrincipal(U_ROOT, D_ROOT, DataScope.DEPT)))
                .containsExactlyInAnyOrder(U_ROOT, U_MINE);
    }

    @Test
    @DisplayName("dept_tree → caller sees its department and descendants, not an unrelated branch")
    void dept_tree_sees_subtree_only() {
        assertThat(visibleProbes(new DataScopePrincipal(U_ROOT, D_ROOT, DataScope.DEPT_TREE)))
                .containsExactlyInAnyOrder(U_ROOT, U_MINE, U_CHILD)
                .doesNotContain(U_OTHER);
    }

    @Test
    @DisplayName("self → caller sees only rows it created")
    void self_sees_only_own_rows() {
        assertThat(visibleProbes(new DataScopePrincipal(U_ROOT, D_ROOT, DataScope.SELF)))
                .containsExactlyInAnyOrder(U_ROOT, U_MINE);
    }

    @Test
    @DisplayName("all → caller sees every probe (no predicate)")
    void all_sees_everything() {
        assertThat(visibleProbes(new DataScopePrincipal(U_ROOT, D_ROOT, DataScope.ALL)))
                .containsExactlyInAnyOrder(U_ROOT, U_MINE, U_CHILD, U_OTHER);
    }

    @Test
    @DisplayName("dept scope with a null department → sees nothing (fail-closed)")
    void dept_with_null_dept_sees_nothing() {
        assertThat(visibleProbes(new DataScopePrincipal(U_OTHER, null, DataScope.DEPT)))
                .isEmpty();
    }

    /** Set the scope context, then list our probe users through the real interceptor stack. */
    private Set<String> visibleProbes(DataScopePrincipal principal) {
        TenantContext.set(TENANT);          // the dept resolver + tenant filter need this
        DataScopeContext.set(principal);
        LambdaQueryWrapper<SysUserEntity> w = new LambdaQueryWrapper<SysUserEntity>()
                .likeRight(SysUserEntity::getId, "UDSIT"); // limit to our probes, ignore seeded users
        return userMapper.selectList(w).stream()
                .map(SysUserEntity::getId)
                .collect(Collectors.toSet());
    }

    private void insertUser(Connection c, String id, String deptId, String createdBy) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO sr_sys_user (id, tenant_id, username, password_hash, nickname, status, dept_id, created_by) " +
                "VALUES (?, ?, ?, '{noop}not-a-real-credential', ?, 'active', ?, ?)")) {
            ps.setString(1, id);
            ps.setString(2, TENANT);
            ps.setString(3, id); // username = id (unique per tenant)
            ps.setString(4, id); // nickname (NOT NULL, no default in schema)
            ps.setString(5, deptId);
            ps.setString(6, createdBy);
            ps.executeUpdate();
        }
    }

    private void insertDept(Connection c, String id, String parentId, String name) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO sr_sys_dept (id, tenant_id, parent_id, name, status) VALUES (?, ?, ?, ?, 'active')")) {
            ps.setString(1, id);
            ps.setString(2, TENANT);
            ps.setString(3, parentId); // null for a root
            ps.setString(4, name);
            ps.executeUpdate();
        }
    }

    private void cleanup() throws Exception {
        try (Connection c = dataSource.getConnection();
             Statement st = c.createStatement()) {
            // Hard delete (not the soft-delete @TableLogic path) so no probe residue survives.
            st.executeUpdate("DELETE FROM sr_sys_user WHERE id LIKE 'UDSIT%'");
            st.executeUpdate("DELETE FROM sr_sys_dept WHERE id LIKE 'DDSIT%'");
        }
    }
}
