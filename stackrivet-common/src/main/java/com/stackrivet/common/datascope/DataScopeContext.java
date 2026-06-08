package com.stackrivet.common.datascope;

/**
 * Per-request holder for the caller's {@link DataScopePrincipal}, mirroring
 * {@link com.stackrivet.common.tenant.TenantContext}. Populated by {@code JwtAuthFilter}
 * from the {@code dept_id} + {@code data_scope} JWT claims, read by the MyBatis-Plus
 * data-permission handler on every controlled query, and cleared in the filter's
 * finally block so a Tomcat worker thread cannot leak scope between two requests.
 *
 * <p><b>Why {@link #get()} returns null instead of throwing</b> (unlike
 * {@link com.stackrivet.common.tenant.TenantContext#required()}): data-scope filtering
 * applies ONLY to authenticated user threads. Login (raw JDBC), Flyway seeds and
 * scheduled jobs legitimately run with no scope and must not be filtered — the handler
 * treats a null context as "inject no predicate". This is not fail-open: the only path
 * that must defend against an authenticated user seeing out-of-scope rows always has the
 * context set by {@code JwtAuthFilter}; trusted infrastructure threads run unscoped by
 * design, exactly as they run as the {@code system} audit actor. Fail-closed lives in the
 * decision ({@link DataScope#fromCode} unknown → SELF; dept scope + null dept → DenyAll),
 * not in whether the slot is set.
 */
public final class DataScopeContext {

    private static final ThreadLocal<DataScopePrincipal> CURRENT = new ThreadLocal<>();

    private DataScopeContext() {}

    /** Set the caller's data-scope principal for the current thread. Null is rejected to surface bugs early. */
    public static void set(DataScopePrincipal principal) {
        if (principal == null) {
            throw new IllegalArgumentException("principal must be non-null; do not set a null data-scope context");
        }
        CURRENT.set(principal);
    }

    /** @return the current caller's principal, or {@code null} when this thread has none (non-user thread). */
    public static DataScopePrincipal get() {
        return CURRENT.get();
    }

    /** Release the slot. MUST be called in a finally block at the request boundary. */
    public static void clear() {
        CURRENT.remove();
    }
}
