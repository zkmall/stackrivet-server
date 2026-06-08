package com.stackrivet.system.dept.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.dept.dto.DeptCreateRequest;
import com.stackrivet.system.dept.dto.DeptUpdateRequest;
import com.stackrivet.system.dept.entity.SysDeptEntity;
import com.stackrivet.system.dept.mapper.SysDeptMapper;
import com.stackrivet.system.dept.vo.DeptTreeNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link SysDeptServiceImpl}. Tree-shape invariants (parent
 * existence, cycle detection, delete-with-children guard) get the most
 * coverage — they are the part most likely to break under refactor.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SysDeptServiceImpl · tree integrity")
class SysDeptServiceImplTest {

    @Mock SysDeptMapper mapper;
    @Mock org.springframework.jdbc.core.JdbcTemplate jdbc;
    SysDeptServiceImpl service;

    @BeforeEach
    void setUp() {
        // multitenancy spec §1: every authenticated path sets TenantContext.
        TenantContext.set("default");
        service = new SysDeptServiceImpl(mapper,
                new com.stackrivet.common.id.SnowflakeIdGenerator(), jdbc);
    }

    @AfterEach
    void cleanTenant() {
        TenantContext.clear();
    }

    private static SysDeptEntity dept(String id, String parentId, String name) {
        SysDeptEntity e = new SysDeptEntity();
        e.setId(id);
        e.setTenantId("default");
        e.setParentId(parentId);
        e.setName(name);
        e.setSortOrder(0);
        e.setStatus("active");
        e.setCreatedAt(LocalDateTime.now());
        return e;
    }

    @Test
    @DisplayName("create · unknown parentId → 404")
    void create_unknown_parent_404() {
        when(mapper.selectById("UNKNOWN")).thenReturn(null);
        DeptCreateRequest r = new DeptCreateRequest("UNKNOWN", "child", null, 0, "active");
        assertThatThrownBy(() -> service.create(r))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DEPT_PARENT_NOT_FOUND_404"));
    }

    @Test
    @DisplayName("create · root with no parent succeeds and assigns X-prefix id")
    void create_root_happy() {
        when(mapper.insert(any(SysDeptEntity.class))).thenReturn(1);
        DeptCreateRequest r = new DeptCreateRequest(null, "Engineering", "ENG", 10, "active");
        SysDeptEntity result = service.create(r);
        assertThat(result.getId()).startsWith("X").hasSize(32);
        assertThat(result.getParentId()).isNull();
        assertThat(result.getName()).isEqualTo("Engineering");
        verify(mapper).insert(result);
    }

    @Test
    @DisplayName("create · empty-string parentId is normalised to null (root)")
    void create_empty_parent_to_root() {
        when(mapper.insert(any(SysDeptEntity.class))).thenReturn(1);
        DeptCreateRequest r = new DeptCreateRequest("", "Root2", null, 0, null);
        SysDeptEntity result = service.create(r);
        assertThat(result.getParentId()).isNull();
        assertThat(result.getStatus()).isEqualTo("active"); // default
    }

    @Test
    @DisplayName("create · duplicate code → 409")
    @SuppressWarnings("unchecked")
    void create_duplicate_code_409() {
        SysDeptEntity existing = dept("X1", null, "Engineering");
        existing.setCode("ENG");
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(existing);
        DeptCreateRequest r = new DeptCreateRequest(null, "EngineeringDup", "ENG", 0, null);
        assertThatThrownBy(() -> service.create(r))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DEPT_DUPLICATED_409"));
    }

    @Test
    @DisplayName("update · setting parentId to self → 400 cycle")
    void update_self_parent_cycle() {
        SysDeptEntity self = dept("X1", null, "Root");
        when(mapper.selectById("X1")).thenReturn(self);
        DeptUpdateRequest r = new DeptUpdateRequest("X1", null, null, null, null);
        assertThatThrownBy(() -> service.update("X1", r))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DEPT_PARENT_CYCLE_400"));
    }

    @Test
    @DisplayName("update · moving root under one of its descendants → 400 cycle")
    @SuppressWarnings("unchecked")
    void update_descendant_parent_cycle() {
        SysDeptEntity root  = dept("X1", null, "Root");
        SysDeptEntity child = dept("X2", "X1", "Child");
        SysDeptEntity grand = dept("X3", "X2", "Grand");

        when(mapper.selectById("X1")).thenReturn(root);
        // requireParentExists on X3:
        when(mapper.selectById("X3")).thenReturn(grand);
        // listAll() for descendantsOf("X1") → returns all 3
        lenient().when(mapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(root, child, grand));

        DeptUpdateRequest r = new DeptUpdateRequest("X3", null, null, null, null);
        assertThatThrownBy(() -> service.update("X1", r))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DEPT_PARENT_CYCLE_400"));
    }

    @Test
    @DisplayName("update · empty-string parentId moves to root")
    void update_to_root() {
        SysDeptEntity child = dept("X2", "X1", "Child");
        when(mapper.selectById("X2")).thenReturn(child);
        when(mapper.updateById(any(SysDeptEntity.class))).thenReturn(1);

        DeptUpdateRequest r = new DeptUpdateRequest("", null, null, null, null);
        SysDeptEntity result = service.update("X2", r);
        assertThat(result.getParentId()).isNull();
    }

    @Test
    @DisplayName("delete · refused when children exist → 409")
    @SuppressWarnings("unchecked")
    void delete_with_children_refused() {
        SysDeptEntity existing = dept("X1", null, "Root");
        when(mapper.selectById("X1")).thenReturn(existing);
        when(mapper.selectCount(any(Wrapper.class))).thenReturn(2L);

        assertThatThrownBy(() -> service.delete("X1"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DEPT_HAS_CHILDREN_409"))
                .hasMessageContaining("2");
        verify(mapper, never()).deleteById(any(java.io.Serializable.class));
    }

    @Test
    @DisplayName("delete · refused when users are still assigned → 409")
    @SuppressWarnings("unchecked")
    void delete_with_users_refused() {
        SysDeptEntity leaf = dept("X9", "X1", "Leaf");
        when(mapper.selectById("X9")).thenReturn(leaf);
        when(mapper.selectCount(any(Wrapper.class))).thenReturn(0L); // no children
        // count query is tenant-scoped (raw JdbcTemplate bypasses the MyBatis tenant interceptor)
        when(jdbc.queryForObject(anyString(), eq(Long.class), eq("X9"), eq("default"))).thenReturn(3L);

        assertThatThrownBy(() -> service.delete("X9"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DEPT_HAS_USERS_409"))
                .hasMessageContaining("3");
        verify(mapper, never()).deleteById(any(java.io.Serializable.class));
    }

    @Test
    @DisplayName("delete · happy path when leaf with no users")
    @SuppressWarnings("unchecked")
    void delete_leaf_ok() {
        SysDeptEntity leaf = dept("X9", "X1", "Leaf");
        when(mapper.selectById("X9")).thenReturn(leaf);
        when(mapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(jdbc.queryForObject(anyString(), eq(Long.class), eq("X9"), eq("default"))).thenReturn(0L);
        when(mapper.deleteById((java.io.Serializable) "X9")).thenReturn(1);

        service.delete("X9");
        verify(mapper).deleteById((java.io.Serializable) "X9");
    }

    @Test
    @DisplayName("tree · builds nested forest from flat list")
    @SuppressWarnings("unchecked")
    void tree_builds_forest() {
        SysDeptEntity root  = dept("X1", null, "Root");
        SysDeptEntity a     = dept("X2", "X1", "A");
        SysDeptEntity b     = dept("X3", "X1", "B");
        SysDeptEntity aa    = dept("X4", "X2", "AA");
        when(mapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(root, a, b, aa));

        List<DeptTreeNode> forest = service.tree();
        assertThat(forest).hasSize(1);
        DeptTreeNode rootNode = forest.get(0);
        assertThat(rootNode.getId()).isEqualTo("X1");
        assertThat(rootNode.getChildren()).hasSize(2);
        assertThat(rootNode.getChildren().stream().map(DeptTreeNode::getId))
                .containsExactly("X2", "X3");
        // A's child AA correctly nested
        DeptTreeNode aNode = rootNode.getChildren().get(0);
        assertThat(aNode.getChildren()).hasSize(1);
        assertThat(aNode.getChildren().get(0).getId()).isEqualTo("X4");
    }

    @Test
    @DisplayName("tree · orphans surface at root")
    @SuppressWarnings("unchecked")
    void tree_orphans_surface() {
        SysDeptEntity root   = dept("X1", null, "Root");
        // X9's parent X8 is missing (soft-deleted scenario)
        SysDeptEntity orphan = dept("X9", "X8", "Orphan");
        when(mapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(root, orphan));

        List<DeptTreeNode> forest = service.tree();
        // Both root and orphan end up at top level so the admin can fix it.
        assertThat(forest).extracting(DeptTreeNode::getId)
                .containsExactlyInAnyOrder("X1", "X9");
    }
}
