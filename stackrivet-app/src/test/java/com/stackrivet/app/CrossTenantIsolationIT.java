package com.stackrivet.app;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.dict.dto.DictItemUpdateRequest;
import com.stackrivet.system.dict.service.SysDictItemService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reversible cross-tenant isolation proof for the {@code wire-tenant-context}
 * change (tasks §5.2 / §5.3). This is the automated, CI-runnable replacement
 * for the manual "insert a tenant=qa row and eyeball the list" acceptance step.
 *
 * <p>Strategy: setup/teardown use <b>raw JDBC</b> so the test fixture is
 * independent of the very interceptor under test. The assertions go through
 * {@link SysUserMapper} so the {@code TenantLineInnerInterceptor} predicate is
 * exercised exactly as production traffic exercises it.
 *
 * <ol>
 *   <li>insert a {@code sr_sys_user} row stamped {@code tenant_id='qa'} via raw SQL;</li>
 *   <li>with {@code TenantContext='default'}, the mapper MUST NOT return it (isolation);</li>
 *   <li>with {@code TenantContext='qa'}, the mapper MUST return it (the predicate is dynamic);</li>
 *   <li>raw-SQL delete the row in teardown (so the live DB is left exactly as found).</li>
 * </ol>
 *
 * Dormant by default (same {@code stackrivet.it.enabled} gate as the other ITs);
 * runs in the cross-db CI matrix against MySQL 8.4 + PostgreSQL 18.4, which is
 * what closes wire-tenant-context §5.3.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles(resolver = ProfilesFromSystemProperty.class)
@EnabledIfSystemProperty(named = "stackrivet.it.enabled", matches = "true")
class CrossTenantIsolationIT {

    private static final String QA_TENANT = "qa";
    private static final String QA_USER_ID = "UQA00000000000000000000000IT01";
    private static final String QA_USERNAME = "qa-isolation-probe";

    // Dict type stamped tenant=qa + a child item (sr_sys_dict_item is un-tenanted; its
    // tenant scope is its parent type). Proves the SysDictItemService parent-tenant guard.
    private static final String QA_DICT_TYPE_ID = "DQA00000000000000000000000IT01";
    private static final String QA_DICT_ITEM_ID = "IQA00000000000000000000000IT01";

    @Autowired DataSource dataSource;
    @Autowired SysUserMapper userMapper;
    @Autowired SysDictItemService dictItemService;

    @BeforeEach
    void insertForeignTenantRow() throws Exception {
        cleanup(); // defensive: remove any leftover from a previously-crashed run
        try (Connection c = dataSource.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO sr_sys_user " +
                     "(id, tenant_id, username, password_hash, nickname, status) " +
                     "VALUES (?, ?, ?, ?, ?, 'active')")) {
            ps.setString(1, QA_USER_ID);
            ps.setString(2, QA_TENANT);
            ps.setString(3, QA_USERNAME);
            ps.setString(4, "{noop}not-a-real-credential");
            ps.setString(5, "QA Isolation Probe");
            ps.executeUpdate();
        }
        try (Connection c = dataSource.getConnection();
             PreparedStatement type = c.prepareStatement(
                     "INSERT INTO sr_sys_dict_type (id, tenant_id, code, name, status) " +
                     "VALUES (?, ?, ?, ?, 'active')");
             PreparedStatement item = c.prepareStatement(
                     "INSERT INTO sr_sys_dict_item (id, dict_type_id, label, value, status) " +
                     "VALUES (?, ?, ?, ?, 'active')")) {
            type.setString(1, QA_DICT_TYPE_ID);
            type.setString(2, QA_TENANT);
            type.setString(3, "qa_isolation_probe");
            type.setString(4, "QA Isolation Probe Type");
            type.executeUpdate();
            item.setString(1, QA_DICT_ITEM_ID);
            item.setString(2, QA_DICT_TYPE_ID);
            item.setString(3, "QA Probe Item");
            item.setString(4, "qa_probe_value");
            item.executeUpdate();
        }
    }

    @AfterEach
    void teardown() throws Exception {
        cleanup();
        TenantContext.clear();
    }

    private void cleanup() throws Exception {
        try (Connection c = dataSource.getConnection();
             Statement st = c.createStatement()) {
            // Hard delete (not the soft-delete @TableLogic path) so no probe
            // residue survives in the live DB.
            st.executeUpdate("DELETE FROM sr_sys_user WHERE id = '" + QA_USER_ID + "'");
            st.executeUpdate("DELETE FROM sr_sys_dict_item WHERE id = '" + QA_DICT_ITEM_ID + "'");
            st.executeUpdate("DELETE FROM sr_sys_dict_type WHERE id = '" + QA_DICT_TYPE_ID + "'");
        }
    }

    private boolean qaDictItemExists() throws Exception {
        try (Connection c = dataSource.getConnection();
             Statement st = c.createStatement();
             var rs = st.executeQuery(
                     "SELECT COUNT(*) FROM sr_sys_dict_item WHERE id = '" + QA_DICT_ITEM_ID + "'")) {
            return rs.next() && rs.getInt(1) == 1;
        }
    }

    @Test
    @DisplayName("default tenant CANNOT see a tenant=qa row (read isolation)")
    void default_tenant_cannot_see_qa_row() {
        TenantContext.set("default");
        LambdaQueryWrapper<SysUserEntity> w = new LambdaQueryWrapper<SysUserEntity>()
                .eq(SysUserEntity::getId, QA_USER_ID);
        var rows = userMapper.selectList(w);
        assertThat(rows)
                .as("tenant=qa row must be invisible to a tenant=default caller")
                .isEmpty();
    }

    @Test
    @DisplayName("qa tenant CAN see its own row (the predicate is dynamic, not hard-coded default)")
    void qa_tenant_sees_its_row() {
        TenantContext.set(QA_TENANT);
        LambdaQueryWrapper<SysUserEntity> w = new LambdaQueryWrapper<SysUserEntity>()
                .eq(SysUserEntity::getId, QA_USER_ID);
        var rows = userMapper.selectList(w);
        assertThat(rows)
                .as("tenant=qa caller must see the tenant=qa row")
                .hasSize(1);
        assertThat(rows.get(0).getUsername()).isEqualTo(QA_USERNAME);
        assertThat(rows.get(0).getTenantId()).isEqualTo(QA_TENANT);
    }

    @Test
    @DisplayName("default tenant CANNOT update or delete a tenant=qa dict item (P0 write isolation)")
    void default_tenant_cannot_write_qa_dict_item() throws Exception {
        TenantContext.set("default");
        // sr_sys_dict_item is interceptor-ignored, so the row is physically reachable by id;
        // the service must reject it via its tenant-stamped parent type → 404, no mutation.
        assertThatThrownBy(() -> dictItemService.update(
                QA_DICT_ITEM_ID, new DictItemUpdateRequest("hacked-label", null, null, "disabled")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DICT_ITEM_NOT_FOUND_404"));
        assertThatThrownBy(() -> dictItemService.delete(QA_DICT_ITEM_ID))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DICT_ITEM_NOT_FOUND_404"));
        assertThat(qaDictItemExists())
                .as("the tenant=qa dict item must survive a cross-tenant update+delete attempt")
                .isTrue();
    }

    @Test
    @DisplayName("qa tenant CAN read its own dict item (the parent-type guard is dynamic, not deny-all)")
    void qa_tenant_can_read_its_dict_item() {
        TenantContext.set(QA_TENANT);
        var item = dictItemService.getById(QA_DICT_ITEM_ID);
        assertThat(item.getValue()).isEqualTo("qa_probe_value");
        assertThat(item.getDictTypeId()).isEqualTo(QA_DICT_TYPE_ID);
    }
}
