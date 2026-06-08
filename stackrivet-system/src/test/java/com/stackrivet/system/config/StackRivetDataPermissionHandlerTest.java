package com.stackrivet.system.config;

import com.stackrivet.common.datascope.DataScope;
import com.stackrivet.common.datascope.DataScopeColumns;
import com.stackrivet.common.datascope.DataScopeContext;
import com.stackrivet.common.datascope.DataScopePrincipal;
import com.stackrivet.common.datascope.DeptScopeResolver;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Table;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Translation contract for the data-permission handler: {@link DataScope} → jsqlparser
 * {@code Expression}. No Spring, no DB — the decision is exercised through a stub
 * {@link DeptScopeResolver}, so this proves the SQL each scope emits (and the fail-closed
 * paths) deterministically. The live-DB proof that the emitted SQL actually filters rows
 * is {@code DataScopeEnforcementIT}.
 *
 * <p>Both sides of every assertion are normalised through the same parser
 * ({@code CCJSqlParserUtil...toString()}) so the test is immune to incidental spacing.
 */
@DisplayName("StackRivetDataPermissionHandler · scope → jsqlparser predicate")
class StackRivetDataPermissionHandlerTest {

    private static final Table USER = new Table("sr_sys_user");

    private static final Map<String, DataScopeColumns> CONTROLLED =
            Map.of("sr_sys_user", new DataScopeColumns("dept_id", "created_by"));

    // D-root → [D-root, D-child1, D-child2]; anything else → itself only.
    private static final DeptScopeResolver DEPTS = deptId ->
            "D-root".equals(deptId) ? List.of("D-root", "D-child1", "D-child2") : List.of(deptId);

    private final StackRivetDataPermissionHandler handler =
            new StackRivetDataPermissionHandler(CONTROLLED, DEPTS);

    @AfterEach
    void clear() {
        DataScopeContext.clear();
    }

    private static String sql(String cond) throws JSQLParserException {
        return CCJSqlParserUtil.parseCondExpression(cond).toString();
    }

    private static void asCaller(String userId, String deptId, DataScope scope) {
        DataScopeContext.set(new DataScopePrincipal(userId, deptId, scope));
    }

    @Test
    @DisplayName("no DataScopeContext (login JDBC / seed / job) → no predicate")
    void no_context_no_predicate() {
        assertThat(handler.getSqlSegment(USER, null, "ms")).isNull();
    }

    @Test
    @DisplayName("table not declared by any contributor → no predicate")
    void unlisted_table_no_predicate() {
        asCaller("U1", "D1", DataScope.DEPT);
        assertThat(handler.getSqlSegment(new Table("sr_sys_role"), null, "ms")).isNull();
    }

    @Test
    @DisplayName("all → no predicate")
    void all_no_predicate() {
        asCaller("U1", "D1", DataScope.ALL);
        assertThat(handler.getSqlSegment(USER, null, "ms")).isNull();
    }

    @Test
    @DisplayName("self → created_by = caller userId")
    void self_filters_owner() throws JSQLParserException {
        asCaller("U1", "D1", DataScope.SELF);
        assertThat(handler.getSqlSegment(USER, null, "ms").toString())
                .isEqualTo(sql("sr_sys_user.created_by = 'U1'"));
    }

    @Test
    @DisplayName("dept → dept_id = caller's own dept")
    void dept_filters_own_dept() throws JSQLParserException {
        asCaller("U1", "D1", DataScope.DEPT);
        assertThat(handler.getSqlSegment(USER, null, "ms").toString())
                .isEqualTo(sql("sr_sys_user.dept_id = 'D1'"));
    }

    @Test
    @DisplayName("dept_tree → dept_id IN (self + descendants)")
    void dept_tree_filters_subtree() throws JSQLParserException {
        asCaller("U1", "D-root", DataScope.DEPT_TREE);
        assertThat(handler.getSqlSegment(USER, null, "ms").toString())
                .isEqualTo(sql("sr_sys_user.dept_id IN ('D-root', 'D-child1', 'D-child2')"));
    }

    @Test
    @DisplayName("dept scope with a null dept → 1 = 0 (deny, never open)")
    void dept_null_dept_denies() throws JSQLParserException {
        asCaller("U9", null, DataScope.DEPT);
        assertThat(handler.getSqlSegment(USER, null, "ms").toString()).isEqualTo(sql("1 = 0"));
    }

    @Test
    @DisplayName("a malformed id value collapses to 1 = 0 — never interpolated into SQL")
    void malformed_id_denies() throws JSQLParserException {
        asCaller("U1", "D1'; DROP TABLE sr_sys_user; --", DataScope.DEPT);
        assertThat(handler.getSqlSegment(USER, null, "ms").toString()).isEqualTo(sql("1 = 0"));
    }

    @Test
    @DisplayName("the predicate is alias-qualified when the query aliases the table (joins)")
    void aliased_table_qualifies_by_alias() throws JSQLParserException {
        asCaller("U1", "D1", DataScope.DEPT);
        Table aliased = new Table("sr_sys_user");
        aliased.setAlias(new net.sf.jsqlparser.expression.Alias("u"));
        assertThat(handler.getSqlSegment(aliased, null, "ms").toString())
                .isEqualTo(sql("u.dept_id = 'D1'"));
    }
}
