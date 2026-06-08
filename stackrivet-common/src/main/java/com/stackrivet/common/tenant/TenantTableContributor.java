package com.stackrivet.common.tenant;

import java.util.Set;

/**
 * SPI for a module to declare the database tables it owns that DO NOT carry a
 * {@code tenant_id} column, and must therefore be excluded from the
 * tenant-line interceptor's {@code AND tenant_id = ?} predicate.
 *
 * <p>Why this exists: the tenant interceptor is a
 * single global bean that governs every module's queries, but its ignore-list
 * used to be a hard-coded {@code Set} inside {@code stackrivet-system}. A new
 * module adding a no-{@code tenant_id} table had to edit a file in a module it
 * does not own, or its queries would fail at runtime with "unknown column
 * tenant_id". This SPI inverts that: each module contributes its own no-tenant
 * tables next to its own code, and the interceptor aggregates every
 * contributor bean on the classpath.
 *
 * <p>The interface is intentionally pure (lives in the {@code common} leaf, no
 * MyBatis-Plus / jsqlparser dependency) so any module — including ones that
 * never touch the MP config — can declare its tables by providing a
 * {@code @Component} that implements it.
 *
 * <p>Example:
 * <pre>{@code
 * @Component
 * class AuditTenantTables implements TenantTableContributor {
 *     public Set<String> noTenantTables() {
 *         return Set.of("sr_audit_operation_log", "sr_audit_login_log", "sr_audit_exception_log");
 *     }
 * }
 * }</pre>
 */
public interface TenantTableContributor {

    /**
     * @return the set of fully-qualified table names this module owns that have
     *         no {@code tenant_id} column (junction tables stamped via a parent,
     *         FK-scoped child tables, deliberately cross-tenant tables like audit
     *         logs). Never {@code null}; return {@link Set#of()} for none.
     */
    Set<String> noTenantTables();
}
