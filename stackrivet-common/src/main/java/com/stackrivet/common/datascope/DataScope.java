package com.stackrivet.common.datascope;

import java.util.Collection;
import java.util.List;

/**
 * Row-level data scope, persisted per role in {@code sr_sys_role.data_scope}
 * ({@code self / dept / dept_tree / all}). This enum is the single source of truth for
 * the four scopes and their semantics.
 *
 * <p><b>Strategy via enum</b>: each constant
 * implements {@link #buildPredicate} for its own scope, so the data-permission handler
 * never branches on the scope value (no {@code if (scope == ...)} ladders in services).
 * The predicate it returns is a framework-free {@link DataScopePredicate} (§5.4 — the
 * Policy is unit-testable without a DB or jsqlparser).
 *
 * <p><b>Fail-closed by construction</b>: {@link #fromCode} maps any unknown value to
 * {@link #SELF} (never {@link #ALL}); a {@code dept}/{@code dept_tree} scope with a null
 * department yields {@link DataScopePredicate#DENY_ALL} (see nothing, not everything).
 */
public enum DataScope {

    /** Only rows the caller created ({@code created_by = me}). Most restrictive; the fail-closed default. */
    SELF("self", 0) {
        @Override
        public DataScopePredicate buildPredicate(DataScopePrincipal p, DataScopeColumns cols, DeptScopeResolver depts) {
            return new DataScopePredicate.InValues(cols.ownerColumn(), List.of(p.userId()));
        }
    },

    /** Rows owned by the caller's own department ({@code dept_id = my dept}). */
    DEPT("dept", 1) {
        @Override
        public DataScopePredicate buildPredicate(DataScopePrincipal p, DataScopeColumns cols, DeptScopeResolver depts) {
            if (isBlank(p.deptId())) {
                return DataScopePredicate.DENY_ALL; // dept scope but no department → see nothing
            }
            return new DataScopePredicate.InValues(cols.deptColumn(), List.of(p.deptId()));
        }
    },

    /** Rows owned by the caller's department or any descendant ({@code dept_id IN subtree}). */
    DEPT_TREE("dept_tree", 2) {
        @Override
        public DataScopePredicate buildPredicate(DataScopePrincipal p, DataScopeColumns cols, DeptScopeResolver depts) {
            if (isBlank(p.deptId())) {
                return DataScopePredicate.DENY_ALL;
            }
            List<String> ids = depts.selfAndDescendants(p.deptId());
            if (ids == null || ids.isEmpty()) {
                return DataScopePredicate.DENY_ALL;
            }
            return new DataScopePredicate.InValues(cols.deptColumn(), ids);
        }
    },

    /** Every row — no predicate. Held by super-admin (seeded {@code data_scope='all'}). */
    ALL("all", 3) {
        @Override
        public DataScopePredicate buildPredicate(DataScopePrincipal p, DataScopeColumns cols, DeptScopeResolver depts) {
            return DataScopePredicate.NO_FILTER;
        }
    };

    private final String code;
    private final int rank;

    DataScope(String code, int rank) {
        this.code = code;
        this.rank = rank;
    }

    /** The persisted {@code data_scope} string for this scope. */
    public String code() {
        return code;
    }

    /** Breadth rank for the widest-wins merge ({@code self}=0 … {@code all}=3). */
    public int rank() {
        return rank;
    }

    /**
     * The row filter this scope resolves to for {@code principal} on a table with
     * {@code cols}. {@code depts} is consulted only by {@link #DEPT_TREE}.
     *
     * @return a {@link DataScopePredicate} — never null
     */
    public abstract DataScopePredicate buildPredicate(DataScopePrincipal principal, DataScopeColumns cols, DeptScopeResolver depts);

    /**
     * Parse a persisted {@code data_scope} code. <b>Fail-closed</b>: any unknown or null
     * value maps to {@link #SELF} (the most restrictive scope), never {@link #ALL}.
     */
    public static DataScope fromCode(String code) {
        if (code != null) {
            for (DataScope s : values()) {
                if (s.code.equals(code)) {
                    return s;
                }
            }
        }
        return SELF;
    }

    /**
     * True iff {@code code} is one of the defined scope codes. Unlike {@link #fromCode} (which
     * fail-closes any unknown value to {@link #SELF}), this reports validity — use it for request
     * validation so a typo is rejected rather than silently downgraded.
     */
    public static boolean isValidCode(String code) {
        if (code == null) {
            return false;
        }
        for (DataScope s : values()) {
            if (s.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The widest scope across a user's role grants ({@code all > dept_tree > dept > self}).
     * A null/empty collection — a user with no scoped role — yields {@link #SELF}.
     */
    public static DataScope widest(Collection<String> codes) {
        DataScope widest = SELF;
        if (codes != null) {
            for (String c : codes) {
                DataScope s = fromCode(c);
                if (s.rank > widest.rank) {
                    widest = s;
                }
            }
        }
        return widest;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
