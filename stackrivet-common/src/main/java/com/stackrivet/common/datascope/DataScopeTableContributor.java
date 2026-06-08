package com.stackrivet.common.datascope;

import java.util.Map;

/**
 * SPI for a module to declare which of its tables are data-scope controlled, and the
 * two columns each exposes for filtering ({@code dept_id}-like + {@code created_by}-like).
 *
 * <p>Mirrors {@link com.stackrivet.common.tenant.TenantTableContributor}: a pure
 * interface in the {@code common} leaf (no MyBatis-Plus / jsqlparser dependency) so any
 * module — including generated business modules — can opt a table in by providing a
 * {@code @Component} next to its own code, without editing {@code stackrivet-system}. The
 * data-permission handler aggregates every contributor bean on the classpath.
 *
 * <p><b>Default is OFF</b>: a table not declared by any contributor receives no
 * data-scope predicate. This is the inverse of the tenant interceptor's default-ON, and
 * is deliberate (ADR-0005 §备选 E): a table with no dept/owner column cannot be
 * data-scoped at all, so coverage is opt-in. Fail-closed lives in the <i>decision</i>
 * (unknown scope → {@link DataScope#SELF}; null dept on a dept scope → DenyAll), not in
 * table coverage.
 *
 * <p>Example:
 * <pre>{@code
 * @Component
 * class SystemDataScopeTables implements DataScopeTableContributor {
 *     public Map<String, DataScopeColumns> dataScopeTables() {
 *         return Map.of("sr_sys_user", new DataScopeColumns("dept_id", "created_by"));
 *     }
 * }
 * }</pre>
 */
public interface DataScopeTableContributor {

    /**
     * @return map of {@code table name → columns} for the data-scope-controlled tables
     *         this module owns. Never {@code null}; return {@link Map#of()} for none.
     */
    Map<String, DataScopeColumns> dataScopeTables();
}
