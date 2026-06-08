package com.stackrivet.audit.support;

import com.stackrivet.common.tenant.TenantTableContributor;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Declares the audit module's three log tables as having no {@code tenant_id}
 * column, so the tenant-line interceptor excludes them from its
 * {@code AND tenant_id = ?} predicate.
 *
 * <p>Audit logs are deliberately cross-tenant: a platform super-admin reading
 * operation / login / exception logs sees activity across every tenant. This
 * is the architecturally-correct exception to tenant isolation.
 *
 * <p>Before the {@link TenantTableContributor} SPI, these table names were
 * hard-coded inside {@code stackrivet-system}'s MybatisPlusConfig — a module
 * the audit team does not own. Declaring them here
 * keeps the audit module's tenancy decision next to the audit code.
 */
@Component
public class AuditTenantTables implements TenantTableContributor {

    @Override
    public Set<String> noTenantTables() {
        return Set.of(
                "sr_audit_operation_log",
                "sr_audit_login_log",
                "sr_audit_exception_log"
        );
    }
}
