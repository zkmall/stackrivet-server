package com.stackrivet.common.datascope;

import java.util.List;

/**
 * Resolves a department id to the set of department ids visible under the
 * {@code dept_tree} scope: the department itself plus every descendant.
 *
 * <p>A pure interface in the {@code common} leaf (no MyBatis / JDBC type leaks here)
 * so {@link DataScope#DEPT_TREE} can ask for descendants without the decision core
 * depending on the persistence layer. The real implementation — an iterative,
 * cross-dialect, tenant-scoped breadth-first walk over {@code sr_sys_dept.parent_id} —
 * lives in {@code stackrivet-system}, mirroring how the jsqlparser handler sits where
 * MyBatis-Plus is (ADR-0001).
 */
public interface DeptScopeResolver {

    /**
     * @param deptId the caller's own department id (never null when called —
     *               {@link DataScope#DEPT_TREE} guards the null case as DenyAll first)
     * @return an ordered, de-duplicated list containing {@code deptId} and every
     *         descendant department id; never empty (always contains {@code deptId}).
     */
    List<String> selfAndDescendants(String deptId);
}
