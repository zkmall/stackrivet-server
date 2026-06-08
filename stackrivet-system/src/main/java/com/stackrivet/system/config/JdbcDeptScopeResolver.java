package com.stackrivet.system.config;

import com.stackrivet.common.datascope.DeptScopeResolver;
import com.stackrivet.common.tenant.TenantContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Resolves a department's {@code self + descendants} set for the {@code dept_tree} scope
 * by walking {@code sr_sys_dept.parent_id} breadth-first.
 *
 * <p>Deliberately <b>iterative, not a recursive CTE</b>: {@code WITH RECURSIVE} syntax and
 * semantics differ across MySQL 8 / PostgreSQL, while a level-by-level loop of simple
 * {@code WHERE parent_id = ?} queries is identical on both (
 * cross-dialect rule). It uses a raw {@code JdbcTemplate} so it never re-enters
 * the MyBatis interceptor chain (no recursion — {@code sr_sys_dept}
 * is not itself data-scoped), and is tenant-scoped via {@link TenantContext} so descendant
 * resolution never crosses tenants. {@code idx_dept_parent} backs each step.
 */
@Component
public class JdbcDeptScopeResolver implements DeptScopeResolver {

    /** Cycle guard: a corrupt {@code parent_id} loop can never spin this resolver forever. */
    private static final int MAX_DEPTH = 64;

    private static final String CHILDREN_SQL =
            "SELECT id FROM sr_sys_dept WHERE deleted = ? AND tenant_id = ? AND parent_id = ?";

    private final JdbcTemplate jdbc;

    public JdbcDeptScopeResolver(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<String> selfAndDescendants(String deptId) {
        String tenantId = TenantContext.required();
        Set<String> all = new LinkedHashSet<>();
        all.add(deptId);

        List<String> frontier = List.of(deptId);
        int depth = 0;
        while (!frontier.isEmpty() && depth++ < MAX_DEPTH) {
            List<String> next = new ArrayList<>();
            for (String parent : frontier) {
                // boolean false param is cross-dialect: PG BOOLEAN native, MySQL TINYINT(1)
                // mapped by Connector/J. Soft-deleted departments drop out of the tree.
                List<String> children = jdbc.queryForList(CHILDREN_SQL, String.class, false, tenantId, parent);
                for (String child : children) {
                    if (all.add(child)) {
                        next.add(child);
                    }
                }
            }
            frontier = next;
        }
        return new ArrayList<>(all);
    }
}
