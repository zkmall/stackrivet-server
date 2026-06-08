package com.stackrivet.common.tenant;

/**
 * Per-request tenant identifier propagated through a {@link ThreadLocal}.
 * Populated by the JWT auth filter from the {@code tenant_id} claim, read by
 * the MyBatis-Plus {@code TenantLineInnerInterceptor} on every protected
 * query, and cleared in the filter's finally block so a Tomcat worker thread
 * cannot leak a tenant between two consecutive requests.
 *
 * <p>Mirrors the {@code TraceIdHolder} shape on purpose: no Spring dependency,
 * static API, leaf-of-the-graph utility owned by {@code stackrivet-common}.
 *
 * <p>Contract (see {@code openspec/specs/multitenancy/spec.md}):
 * <ul>
 *   <li>{@link #set(String)} is called once per request by {@code JwtAuthFilter}.</li>
 *   <li>{@link #required()} throws {@link IllegalStateException} when no tenant is
 *       set — callers in code paths that genuinely run outside an authenticated
 *       request (Flyway seeds, scheduled jobs) MUST {@link #set} explicitly.</li>
 *   <li>{@link #clear()} runs in the filter's finally block to release the slot.</li>
 * </ul>
 *
 * <p>Note: the M1 single-tenant Community edition writes {@code "default"} into the
 * JWT claim, so {@link #required()} returns {@code "default"} for every request
 * until multi-tenant provisioning ships in a Pro-edition change.
 */
public final class TenantContext {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private TenantContext() {}

    /** Set the tenant for the current thread. Null is rejected to surface programming errors early. */
    public static void set(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("tenantId must be non-blank");
        }
        CURRENT.set(tenantId);
    }

    /** @return the current tenant id, or {@code null} if none was set. */
    public static String get() {
        return CURRENT.get();
    }

    /**
     * @return the current tenant id.
     * @throws IllegalStateException when called outside an authenticated request and no
     *                               tenant was explicitly {@link #set}.
     */
    public static String required() {
        String tenantId = CURRENT.get();
        if (tenantId == null) {
            throw new IllegalStateException(
                    "TenantContext is not set on this thread. " +
                    "Authenticated paths populate it from the JWT tenant_id claim via JwtAuthFilter; " +
                    "code that runs outside a request (Flyway seeds, scheduled jobs) must call " +
                    "TenantContext.set(...) explicitly before reading.");
        }
        return tenantId;
    }

    /** Release the slot. MUST be called in a finally block at request boundary. */
    public static void clear() {
        CURRENT.remove();
    }
}
