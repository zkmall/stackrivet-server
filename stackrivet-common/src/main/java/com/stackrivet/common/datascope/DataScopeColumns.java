package com.stackrivet.common.datascope;

/**
 * The two columns a data-scope-controlled table exposes for filtering:
 * <ul>
 *   <li>{@code deptColumn} — the owning department, used by {@code dept} / {@code dept_tree};</li>
 *   <li>{@code ownerColumn} — the row creator, used by {@code self}.</li>
 * </ul>
 * Declared per table by a {@link DataScopeTableContributor} (e.g.
 * {@code sr_sys_user → new DataScopeColumns("dept_id", "created_by")}).
 *
 * <p>Pure value type, no framework dependency — lives in the {@code common} leaf.
 */
public record DataScopeColumns(String deptColumn, String ownerColumn) {
    public DataScopeColumns {
        if (deptColumn == null || deptColumn.isBlank()) {
            throw new IllegalArgumentException("deptColumn must be non-blank");
        }
        if (ownerColumn == null || ownerColumn.isBlank()) {
            throw new IllegalArgumentException("ownerColumn must be non-blank");
        }
    }
}
