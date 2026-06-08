package com.stackrivet.common.datascope;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pure unit tests for the data-scope decision core. No Spring, no DB, no jsqlparser —
 * this is exactly the framework-free testability the {@code common}-leaf placement buys
 * Covers fail-closed parsing, the widest-wins
 * multi-role merge, and the per-scope predicate including the deny-on-null-dept path.
 */
@DisplayName("DataScope · fail-closed scope decision core")
class DataScopeTest {

    private static final DataScopeColumns USER_COLS = new DataScopeColumns("dept_id", "created_by");

    // Descendant resolver stub: D-root → [D-root, D-child1, D-child2]; anything else → itself only.
    private static final DeptScopeResolver DEPTS = deptId ->
            "D-root".equals(deptId) ? List.of("D-root", "D-child1", "D-child2") : List.of(deptId);

    @Nested
    @DisplayName("fromCode() is fail-closed")
    class FromCode {
        @Test
        @DisplayName("the four known codes map to their scope")
        void known_codes_map() {
            assertThat(DataScope.fromCode("self")).isEqualTo(DataScope.SELF);
            assertThat(DataScope.fromCode("dept")).isEqualTo(DataScope.DEPT);
            assertThat(DataScope.fromCode("dept_tree")).isEqualTo(DataScope.DEPT_TREE);
            assertThat(DataScope.fromCode("all")).isEqualTo(DataScope.ALL);
        }

        @Test
        @DisplayName("unknown / null / wrong-case map to SELF, never ALL")
        void unknown_maps_to_SELF_not_ALL() {
            assertThat(DataScope.fromCode("garbage")).isEqualTo(DataScope.SELF);
            assertThat(DataScope.fromCode("")).isEqualTo(DataScope.SELF);
            assertThat(DataScope.fromCode(null)).isEqualTo(DataScope.SELF);
            assertThat(DataScope.fromCode("ALL")).isEqualTo(DataScope.SELF); // case-sensitive by design
        }
    }

    @Nested
    @DisplayName("widest() merges multi-role grants, widest wins")
    class Widest {
        @Test
        @DisplayName("all > dept_tree > dept > self")
        void picks_the_widest() {
            assertThat(DataScope.widest(List.of("self", "dept_tree"))).isEqualTo(DataScope.DEPT_TREE);
            assertThat(DataScope.widest(List.of("self", "dept", "all"))).isEqualTo(DataScope.ALL);
            assertThat(DataScope.widest(List.of("dept", "self"))).isEqualTo(DataScope.DEPT);
        }

        @Test
        @DisplayName("empty / null grants resolve to SELF (a user with no scoped role)")
        void empty_or_null_is_SELF() {
            assertThat(DataScope.widest(List.of())).isEqualTo(DataScope.SELF);
            assertThat(DataScope.widest(null)).isEqualTo(DataScope.SELF);
        }

        @Test
        @DisplayName("unknown codes count as SELF in the merge, never widen")
        void unknown_codes_count_as_SELF_in_merge() {
            assertThat(DataScope.widest(List.of("garbage", "junk"))).isEqualTo(DataScope.SELF);
            assertThat(DataScope.widest(List.of("garbage", "dept"))).isEqualTo(DataScope.DEPT);
        }
    }

    @Nested
    @DisplayName("buildPredicate() per scope")
    class BuildPredicate {
        private final DataScopePrincipal caller = new DataScopePrincipal("U1", "D-root", DataScope.SELF);

        @Test
        @DisplayName("self → owner column = my userId")
        void self_filters_owner_by_userId() {
            assertThat(DataScope.SELF.buildPredicate(caller, USER_COLS, DEPTS))
                    .isEqualTo(new DataScopePredicate.InValues("created_by", List.of("U1")));
        }

        @Test
        @DisplayName("dept → dept column = my dept only")
        void dept_filters_dept_by_own_dept() {
            assertThat(DataScope.DEPT.buildPredicate(caller, USER_COLS, DEPTS))
                    .isEqualTo(new DataScopePredicate.InValues("dept_id", List.of("D-root")));
        }

        @Test
        @DisplayName("dept_tree → dept column IN my subtree (self + descendants)")
        void dept_tree_filters_dept_by_subtree() {
            assertThat(DataScope.DEPT_TREE.buildPredicate(caller, USER_COLS, DEPTS))
                    .isEqualTo(new DataScopePredicate.InValues("dept_id", List.of("D-root", "D-child1", "D-child2")));
        }

        @Test
        @DisplayName("all → no predicate")
        void all_is_no_filter() {
            assertThat(DataScope.ALL.buildPredicate(caller, USER_COLS, DEPTS))
                    .isEqualTo(DataScopePredicate.NO_FILTER);
        }
    }

    @Nested
    @DisplayName("fail-closed: a scope that cannot be satisfied denies, never opens")
    class FailClosed {
        @Test
        @DisplayName("dept scope with a null department denies all (1=0), not everything")
        void dept_with_null_dept_denies_all() {
            var noDept = new DataScopePrincipal("U9", null, DataScope.SELF);
            assertThat(DataScope.DEPT.buildPredicate(noDept, USER_COLS, DEPTS))
                    .isEqualTo(DataScopePredicate.DENY_ALL);
        }

        @Test
        @DisplayName("dept_tree scope with a blank department denies all")
        void dept_tree_with_blank_dept_denies_all() {
            var noDept = new DataScopePrincipal("U9", "", DataScope.SELF);
            assertThat(DataScope.DEPT_TREE.buildPredicate(noDept, USER_COLS, DEPTS))
                    .isEqualTo(DataScopePredicate.DENY_ALL);
        }

        @Test
        @DisplayName("InValues rejects an empty value list — callers must use DENY_ALL")
        void inValues_rejects_empty_list() {
            assertThatThrownBy(() -> new DataScopePredicate.InValues("dept_id", List.of()))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
