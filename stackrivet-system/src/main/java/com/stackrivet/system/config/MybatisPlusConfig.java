package com.stackrivet.system.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.DataPermissionInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.stackrivet.common.datascope.DataScopeColumns;
import com.stackrivet.common.datascope.DataScopeTableContributor;
import com.stackrivet.common.datascope.DeptScopeResolver;
import com.stackrivet.common.security.AuthenticatedUserPrincipal;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.common.tenant.TenantTableContributor;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.StringValue;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Cross-module MyBatis-Plus configuration.
 *
 * <ul>
 *   <li>{@link TenantLineInnerInterceptor}: auto-appends {@code AND tenant_id = ?}
 *       to every {@code select}/{@code update}/{@code delete} touching a table
 *       with a {@code tenant_id} column. Read filter is the load-bearing
 *       multitenancy invariant — write-side stamping still lives in each
 *       {@code ServiceImpl#create} via {@link TenantContext#required()} because
 *       MP fills via interceptor only when the INSERT omits the column, and
 *       our services have always supplied it.</li>
 *   <li>{@link PaginationInnerInterceptor}: enables proper count + offset SQL for {@code selectPage}.</li>
 *   <li>{@link OptimisticLockerInnerInterceptor}: honors {@code @Version} columns where present.</li>
 *   <li>{@link MetaObjectHandler}: auto-fills {@code created_at/updated_at/created_by/updated_by}
 *       for entities that annotate them with {@code @TableField(fill = ...)}.</li>
 * </ul>
 *
 * Tenant-interceptor ordering: TenantLineInnerInterceptor MUST be registered
 * BEFORE PaginationInnerInterceptor (MP requirement — multi-tenant predicate
 * goes into the inner query the paginator wraps).
 *
 * <p>The interceptor bean is assembled here (where MyBatis-Plus + jsqlparser
 * are on the classpath) but the no-{@code tenant_id} table ignore-list is NO
 * LONGER hard-coded here. It is aggregated from every {@link TenantTableContributor}
 * bean on the classpath: each module declares its own
 * no-tenant tables next to its own code, so adding a new module's table never
 * requires editing this system-module file. system contributes via
 * {@link SystemTenantTables}; audit contributes via its own
 * {@code AuditTenantTables} in the audit module.
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor(List<TenantTableContributor> contributors,
                                                         List<DataScopeTableContributor> dataScopeContributors,
                                                         DeptScopeResolver deptScopeResolver) {
        // Aggregate the ignore-list from every module's contributor. No module
        // edits another module's file to register a no-tenant table any more.
        Set<String> ignoreTables = contributors.stream()
                .flatMap(c -> c.noTenantTables().stream())
                .collect(Collectors.toUnmodifiableSet());

        // Aggregate the data-scope-controlled tables the same additive way (ADR-0005 / ADR-0001):
        // each module declares its own {table -> columns}; nobody edits this file to opt one in.
        Map<String, DataScopeColumns> controlledTables = dataScopeContributors.stream()
                .flatMap(c -> c.dataScopeTables().entrySet().stream())
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));

        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // Ordering is load-bearing: Tenant -> DataPermission -> Pagination -> OptimisticLocker.
        // Both the tenant and the data-scope predicates MUST land in the inner query that
        // PaginationInnerInterceptor then wraps, so both precede pagination (MP requirement).
        interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(new StackRivetTenantLineHandler(ignoreTables)));
        interceptor.addInnerInterceptor(new DataPermissionInterceptor(
                new StackRivetDataPermissionHandler(controlledTables, deptScopeResolver)));
        // No-arg: MyBatis-Plus auto-detects the dialect (MySQL LIMIT offset,size vs
        // PostgreSQL LIMIT ? OFFSET ?) from the live JDBC connection. Pinning DbType.MYSQL
        // here emitted MySQL pagination SQL against PostgreSQL (cross-DB break).
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor());
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        return interceptor;
    }

    /**
     * Reads the current tenant from {@link TenantContext} for every protected query.
     * <p>
     * Throws {@link IllegalStateException} when called outside an authenticated
     * request — matches multitenancy spec §1 Scenario 2 (no silent fall-back to
     * {@code "default"}). The exception surfaces as HTTP 500 with traceId; this is
     * intentional, because a non-authenticated path running a tenant-scoped query
     * is a programming bug, not a runtime condition.
     */
    static class StackRivetTenantLineHandler implements TenantLineHandler {

        private final Set<String> ignoreTables;

        StackRivetTenantLineHandler(Set<String> ignoreTables) {
            this.ignoreTables = ignoreTables;
        }

        @Override
        public Expression getTenantId() {
            return new StringValue(TenantContext.required());
        }

        @Override
        public String getTenantIdColumn() {
            return "tenant_id";
        }

        @Override
        public boolean ignoreTable(String tableName) {
            return ignoreTables.contains(tableName);
        }
    }

    /**
     * System module's no-{@code tenant_id} tables: junction tables stamped via
     * their parent ({@code sr_sys_user_role}, {@code sr_sys_role_menu},
     * {@code sr_sys_user_post}) and the dict-item child scoped via FK to its
     * tenant-stamped parent ({@code sr_sys_dict_item} → {@code sr_sys_dict_type}).
     * Audit tables are declared by the audit module's own contributor.
     */
    @org.springframework.stereotype.Component
    static class SystemTenantTables implements TenantTableContributor {
        @Override
        public Set<String> noTenantTables() {
            return Set.of(
                    "sr_sys_user_role",
                    "sr_sys_role_menu",
                    "sr_sys_user_post",
                    "sr_sys_dict_item"
            );
        }
    }

    /**
     * System module's data-scope-controlled tables (ADR-0005). {@code sr_sys_user} is the
     * canonical example: {@code dept} / {@code dept_tree} scopes filter on
     * {@code dept_id}, {@code self} filters on {@code created_by}. Other modules opt their
     * own tables in via their own {@link DataScopeTableContributor}; the default is unscoped.
     */
    @org.springframework.stereotype.Component
    static class SystemDataScopeTables implements DataScopeTableContributor {
        @Override
        public Map<String, DataScopeColumns> dataScopeTables() {
            return Map.of("sr_sys_user", new DataScopeColumns("dept_id", "created_by"));
        }
    }

    @Bean
    public MetaObjectHandler metaObjectHandler() {
        return new AuditMetaObjectHandler();
    }

    /**
     * Fills audit columns on insert/update from the current SecurityContext.
     * When there is no authenticated principal (e.g. Flyway seeds, scheduled jobs),
     * the actor falls back to the literal "system".
     */
    static class AuditMetaObjectHandler implements MetaObjectHandler {

        @Override
        public void insertFill(MetaObject metaObject) {
            String actor = currentActor();
            LocalDateTime now = LocalDateTime.now();
            strictInsertFill(metaObject, "createdAt", LocalDateTime.class, now);
            strictInsertFill(metaObject, "updatedAt", LocalDateTime.class, now);
            strictInsertFill(metaObject, "createdBy", String.class, actor);
            strictInsertFill(metaObject, "updatedBy", String.class, actor);
        }

        @Override
        public void updateFill(MetaObject metaObject) {
            String actor = currentActor();
            strictUpdateFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now());
            strictUpdateFill(metaObject, "updatedBy", String.class, actor);
        }

        // Package-private (not private) so MybatisPlusConfigTest can assert the
        // userId-vs-username resolution directly — strictInsertFill needs MP
        // TableInfo metadata that a plain unit-test POJO does not carry.
        String currentActor() {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
                return "system";
            }
            // Stamp the stable snowflake user id (e.g. U000000001) via the typed
            // AuthenticatedUserPrincipal contract, which keeps the audit user_id
            // resolved (never NULL). This
            // keeps created_by/updated_by consistent with asset ownerId and the
            // 'system' sentinel, instead of the mutable username that
            // auth.getName() yields for a JwtPrincipal (whose toString() is the
            // username). Falls back to getName() only for principal types that do
            // not implement the contract.
            Object principal = auth.getPrincipal();
            if (principal instanceof AuthenticatedUserPrincipal p) {
                return p.userId();
            }
            return auth.getName();
        }
    }
}
