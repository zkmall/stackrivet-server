package com.stackrivet.common.datascope;

/**
 * The current caller's data-scope identity for one request:
 * <ul>
 *   <li>{@code userId} — the stable {@code sr_sys_user.id} snowflake (for {@code self});</li>
 *   <li>{@code deptId} — the caller's department id, <b>nullable</b> (a user may have no dept);</li>
 *   <li>{@code scope} — the effective {@link DataScope}, the widest across the caller's
 *       role grants, resolved once at login.</li>
 * </ul>
 *
 * <p>Carried by {@link DataScopeContext} for the request lifetime. A {@code dept} /
 * {@code dept_tree} scope with a null {@code deptId} fails closed to
 * {@link DataScopePredicate#DENY_ALL} in {@link DataScope#buildPredicate}.
 */
public record DataScopePrincipal(String userId, String deptId, DataScope scope) {
    public DataScopePrincipal {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId must be non-blank");
        }
        if (scope == null) {
            throw new IllegalArgumentException("scope must be non-null (use DataScope.SELF for the fail-closed default)");
        }
        // deptId is intentionally nullable — see class Javadoc.
    }
}
