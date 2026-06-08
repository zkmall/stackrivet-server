package com.stackrivet.common.datascope;

import java.util.List;

/**
 * Pure, framework-free description of the row filter a {@link DataScope} resolves
 * to for the current caller.
 *
 * <p>The {@code stackrivet-system} jsqlparser handler translates one of these into
 * an actual SQL {@code Expression}; this type itself has zero MyBatis-Plus /
 * jsqlparser dependency so the scope decision stays unit-testable in the
 * {@code common} leaf (a Policy MUST be
 * unit-testable, must not be scattered in controllers).
 */
public sealed interface DataScopePredicate
        permits DataScopePredicate.NoFilter, DataScopePredicate.DenyAll, DataScopePredicate.InValues {

    /** No predicate — the caller sees every row (scope {@code all}). */
    record NoFilter() implements DataScopePredicate {}

    /** Always-false predicate ({@code 1 = 0}) — the caller sees nothing (fail-closed). */
    record DenyAll() implements DataScopePredicate {}

    /**
     * {@code column IN (values)} — rendered as {@code column = value} when the list
     * holds exactly one element.
     *
     * <p>An empty value list is rejected: callers MUST emit {@link #DENY_ALL} for the
     * "matches nothing" case, so the SQL translator never has to decide what an empty
     * {@code IN ()} means (which differs across dialects and is a classic fail-open trap).
     */
    record InValues(String column, List<String> values) implements DataScopePredicate {
        public InValues {
            if (column == null || column.isBlank()) {
                throw new IllegalArgumentException("column must be non-blank");
            }
            if (values == null || values.isEmpty()) {
                throw new IllegalArgumentException("values must be non-empty; use DataScopePredicate.DENY_ALL for the empty case");
            }
            values = List.copyOf(values);
        }
    }

    /** Shared instance — {@link NoFilter} carries no state. */
    NoFilter NO_FILTER = new NoFilter();

    /** Shared instance — {@link DenyAll} carries no state. */
    DenyAll DENY_ALL = new DenyAll();
}
