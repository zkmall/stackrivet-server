package com.stackrivet.system.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.DataPermissionInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.stackrivet.common.datascope.DataScopeTableContributor;
import com.stackrivet.common.datascope.DeptScopeResolver;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.common.tenant.TenantTableContributor;
import com.stackrivet.security.jwt.JwtAuthFilter;
import com.stackrivet.security.userdetails.SrUserDetails;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.StringValue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the {@link MybatisPlusConfig.StackRivetTenantLineHandler}.
 *
 * <p>We don't spin up Spring + MyBatis + a DB here — that lives in the
 * integration-test profile. The interceptor's load-bearing logic is:
 * (1) it reads the current tenant from {@link TenantContext}, (2) it knows
 * which tables to skip. Both are pure functions, testable without a DB.
 */
@DisplayName("MybatisPlusConfig.StackRivetTenantLineHandler · tenant filter contract")
class MybatisPlusConfigTest {

    // Build the handler with the same aggregated ignore-set the @Bean assembles
    // from every TenantTableContributor (system's junction/dict tables + audit's
    // three log tables). This mirrors what Spring wires at runtime.
    private final java.util.Set<String> aggregatedIgnore = java.util.stream.Stream.concat(
            new MybatisPlusConfig.SystemTenantTables().noTenantTables().stream(),
            java.util.stream.Stream.of(
                    "sr_audit_operation_log", "sr_audit_login_log", "sr_audit_exception_log"))
            .collect(java.util.stream.Collectors.toUnmodifiableSet());

    private final MybatisPlusConfig.StackRivetTenantLineHandler handler =
            new MybatisPlusConfig.StackRivetTenantLineHandler(aggregatedIgnore);

    @AfterEach
    void cleanSlot() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    // --- AuditMetaObjectHandler.currentActor() · created_by/updated_by actor resolution ---
    // Regression guard for the last instance of the principal-id bug class
    // (review 2026-05-29 §3.1): auth.getName() returns the username for a
    // JwtPrincipal (its toString() is the username), so created_by/updated_by
    // were stamped with "admin" instead of the snowflake id "U000000001".
    // currentActor() now resolves via the typed AuthenticatedUserPrincipal
    // contract, consistent with asset ownerId and the seed 'system' sentinel.

    private final MybatisPlusConfig.AuditMetaObjectHandler auditHandler =
            new MybatisPlusConfig.AuditMetaObjectHandler();

    @Test
    @DisplayName("currentActor() resolves the snowflake userId (not username) for a JwtPrincipal")
    void currentActor_resolves_userId_for_jwt_principal() {
        var ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(new UsernamePasswordAuthenticationToken(
                new JwtAuthFilter.JwtPrincipal("U000000001", "admin"), "[PROTECTED]", List.of()));
        SecurityContextHolder.setContext(ctx);
        // Must be the id, not "admin" — created_by/updated_by are varchar(32) id columns.
        assertThat(auditHandler.currentActor()).isEqualTo("U000000001");
    }

    @Test
    @DisplayName("currentActor() resolves userId for an SrUserDetails principal (login-time path)")
    void currentActor_resolves_userId_for_userdetails_principal() {
        var principal = new SrUserDetails("U000000009", "ops", "[PROTECTED]", true, List.of());
        var ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(new UsernamePasswordAuthenticationToken(principal, "[PROTECTED]", List.of()));
        SecurityContextHolder.setContext(ctx);
        assertThat(auditHandler.currentActor()).isEqualTo("U000000009");
    }

    @Test
    @DisplayName("currentActor() falls back to 'system' when there is no authenticated principal")
    void currentActor_system_when_unauthenticated() {
        SecurityContextHolder.clearContext();
        // Flyway seeds / scheduled jobs run outside a request — sentinel, not a username.
        assertThat(auditHandler.currentActor()).isEqualTo("system");
    }

    @Test
    @DisplayName("getTenantId() reads from TenantContext as a SQL string literal")
    void getTenantId_reads_TenantContext() {
        TenantContext.set("tenant-a");
        Expression expr = handler.getTenantId();
        assertThat(expr).isInstanceOf(StringValue.class);
        assertThat(((StringValue) expr).getValue()).isEqualTo("tenant-a");
    }

    @Test
    @DisplayName("getTenantId() throws when TenantContext is empty — never silently returns 'default'")
    void getTenantId_throws_when_unset() {
        // The spec is explicit (multitenancy §1 Scenario 2): no silent fallback.
        // Surfacing IllegalStateException converts "cross-tenant read because
        // nobody set the context" from a data leak into a 500 with traceId.
        assertThatThrownBy(handler::getTenantId)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TenantContext is not set");
    }

    @Test
    @DisplayName("getTenantIdColumn() is the SQL column name 'tenant_id'")
    void column_is_tenant_id() {
        assertThat(handler.getTenantIdColumn()).isEqualTo("tenant_id");
    }

    @Test
    @DisplayName("ignoreTable() skips junction + child + audit tables that have no tenant_id column")
    void ignoreTable_covers_expected_exclusions() {
        // Junction tables (stamped via their parent's tenant)
        assertThat(handler.ignoreTable("sr_sys_user_role")).isTrue();
        assertThat(handler.ignoreTable("sr_sys_role_menu")).isTrue();
        assertThat(handler.ignoreTable("sr_sys_user_post")).isTrue();
        // Child table (scoped via dict_type FK)
        assertThat(handler.ignoreTable("sr_sys_dict_item")).isTrue();
        // Audit tables (deliberately cross-tenant)
        assertThat(handler.ignoreTable("sr_audit_operation_log")).isTrue();
        assertThat(handler.ignoreTable("sr_audit_login_log")).isTrue();
        assertThat(handler.ignoreTable("sr_audit_exception_log")).isTrue();
    }

    @Test
    @DisplayName("ignoreTable() does NOT skip tables that carry tenant_id")
    void ignoreTable_does_not_skip_tenanted_tables() {
        assertThat(handler.ignoreTable("sr_sys_user")).isFalse();
        assertThat(handler.ignoreTable("sr_sys_role")).isFalse();
        assertThat(handler.ignoreTable("sr_sys_menu")).isFalse();
        assertThat(handler.ignoreTable("sr_sys_dept")).isFalse();
        assertThat(handler.ignoreTable("sr_sys_post")).isFalse();
        assertThat(handler.ignoreTable("sr_sys_dict_type")).isFalse();
        assertThat(handler.ignoreTable("sr_sys_param")).isFalse();
    }

    @Test
    @DisplayName("ignoreTable() unknown table defaults to NOT-ignored — new business tables get tenant filter by default")
    void unknown_table_is_not_ignored_by_default() {
        // This default-deny posture is intentional: every future business table
        // gets the tenant predicate unless explicitly added to IGNORE_TENANT_TABLES,
        // matching the"default safe" principle.
        assertThat(handler.ignoreTable("sr_biz_some_future_table")).isFalse();
    }

    // --- mybatisPlusInterceptor() · inner-interceptor chain order (ADR-0005) ---

    @Test
    @DisplayName("chain order is tenant → data-permission → pagination → optimistic-lock")
    void interceptor_chain_order_is_load_bearing() {
        MybatisPlusConfig config = new MybatisPlusConfig();
        DeptScopeResolver resolver = deptId -> List.of(deptId);
        MybatisPlusInterceptor interceptor = config.mybatisPlusInterceptor(
                List.<TenantTableContributor>of(new MybatisPlusConfig.SystemTenantTables()),
                List.<DataScopeTableContributor>of(new MybatisPlusConfig.SystemDataScopeTables()),
                resolver);
        List<InnerInterceptor> chain = interceptor.getInterceptors();
        // Both the tenant and data-scope predicates must land in the inner query the
        // paginator wraps, so both precede pagination (MP requirement / ADR-0005). If a
        // future edit reorders these, this guard fails rather than silently leaking rows.
        assertThat(chain).hasSize(4);
        assertThat(chain.get(0)).isInstanceOf(TenantLineInnerInterceptor.class);
        assertThat(chain.get(1)).isInstanceOf(DataPermissionInterceptor.class);
        assertThat(chain.get(2)).isInstanceOf(PaginationInnerInterceptor.class);
        assertThat(chain.get(3)).isInstanceOf(OptimisticLockerInnerInterceptor.class);
    }
}
