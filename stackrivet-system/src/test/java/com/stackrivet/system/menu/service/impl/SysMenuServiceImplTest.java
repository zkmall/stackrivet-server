package com.stackrivet.system.menu.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.id.SnowflakeIdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.menu.dto.MenuCreateRequest;
import com.stackrivet.system.menu.dto.MenuUpdateRequest;
import com.stackrivet.system.menu.entity.SysMenuEntity;
import com.stackrivet.system.menu.mapper.SysMenuGrantMapper;
import com.stackrivet.system.menu.mapper.SysMenuMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SysMenuServiceImpl · CRUD invariants")
class SysMenuServiceImplTest {

    @Mock SysMenuMapper mapper;
    @Mock SysMenuGrantMapper grantMapper;

    SysMenuServiceImpl service;

    @BeforeEach
    void setUp() {
        // multitenancy spec §1: every authenticated path sets TenantContext.
        TenantContext.set("default");
        service = new SysMenuServiceImpl(mapper, grantMapper, new SnowflakeIdGenerator());
    }

    @AfterEach
    void cleanTenant() {
        TenantContext.clear();
    }

    private MenuCreateRequest createReq(String parentId, String permission) {
        return new MenuCreateRequest(parentId, "menu", "Test menu", "/test",
                "features/test/View", permission, "icon", 0, true, "active");
    }

    @Test
    @DisplayName("getById · 404 on missing")
    void getById_404() {
        when(mapper.selectById("MX")).thenReturn(null);
        assertThatThrownBy(() -> service.getById("MX"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_MENU_NOT_FOUND_404"));
    }

    @Test
    @DisplayName("create · parent not found → 404")
    void create_parentNotFound_404() {
        when(mapper.selectById("M_BAD_PARENT")).thenReturn(null);
        assertThatThrownBy(() -> service.create(createReq("M_BAD_PARENT", null)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_MENU_PARENT_NOT_FOUND_404"));
        verify(mapper, never()).insert(any(SysMenuEntity.class));
    }

    @Test
    @DisplayName("create · duplicate permission → 409 + no insert")
    @SuppressWarnings("unchecked")
    void create_permissionDup_409() {
        SysMenuEntity dup = new SysMenuEntity();
        dup.setId("M_OTHER");
        dup.setPermission("user:list");
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(dup);
        assertThatThrownBy(() -> service.create(createReq(null, "user:list")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_MENU_PERMISSION_DUPLICATED_409"));
        verify(mapper, never()).insert(any(SysMenuEntity.class));
    }

    @Test
    @DisplayName("create · happy path · M-prefix id, defaults applied")
    void create_happy_defaults() {
        // parentId == null AND permission == null → service skips both lookups,
        // so we don't stub selectOne. Only insert is exercised.
        when(mapper.insert(any(SysMenuEntity.class))).thenReturn(1);
        MenuCreateRequest r = new MenuCreateRequest(null, "menu", "A", null, null, null, null, null, null, null);
        service.create(r);
        ArgumentCaptor<SysMenuEntity> captor = ArgumentCaptor.forClass(SysMenuEntity.class);
        verify(mapper, times(1)).insert(captor.capture());
        SysMenuEntity inserted = captor.getValue();
        assertThat(inserted.getId()).startsWith("M").hasSize(32);
        assertThat(inserted.getTenantId()).isEqualTo("default");
        assertThat(inserted.getSortOrder()).isZero();
        assertThat(inserted.getVisible()).isTrue();
        assertThat(inserted.getStatus()).isEqualTo("active");
    }

    @Test
    @DisplayName("update · self-as-parent → 400")
    void update_selfAsParent_400() {
        SysMenuEntity existing = new SysMenuEntity();
        existing.setId("M1");
        when(mapper.selectById("M1")).thenReturn(existing);
        MenuUpdateRequest r = new MenuUpdateRequest("M1", null, null, null, null, null, null, null, null, null);
        assertThatThrownBy(() -> service.update("M1", r))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_MENU_PARENT_CYCLE_400"));
    }

    @Test
    @DisplayName("update · descendant-as-parent → 400 (cycle)")
    @SuppressWarnings("unchecked")
    void update_descendantAsParent_400() {
        SysMenuEntity root = new SysMenuEntity();
        root.setId("M1"); root.setTenantId("default"); root.setParentId(null);
        SysMenuEntity child = new SysMenuEntity();
        child.setId("M2"); child.setTenantId("default"); child.setParentId("M1");
        when(mapper.selectById("M1")).thenReturn(root);
        when(mapper.selectById("M2")).thenReturn(child);
        when(mapper.selectList(any(Wrapper.class))).thenReturn(List.of(root, child));
        MenuUpdateRequest r = new MenuUpdateRequest("M2", null, null, null, null, null, null, null, null, null);
        assertThatThrownBy(() -> service.update("M1", r))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_MENU_PARENT_CYCLE_400"));
    }

    @Test
    @DisplayName("update · permission duplicate → 409")
    @SuppressWarnings("unchecked")
    void update_permissionDup_409() {
        SysMenuEntity existing = new SysMenuEntity();
        existing.setId("M1"); existing.setPermission("old:perm");
        SysMenuEntity dup = new SysMenuEntity();
        dup.setId("M_OTHER"); dup.setPermission("new:perm");
        when(mapper.selectById("M1")).thenReturn(existing);
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(dup);
        MenuUpdateRequest r = new MenuUpdateRequest(null, null, null, null, null, "new:perm", null, null, null, null);
        assertThatThrownBy(() -> service.update("M1", r))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_MENU_PERMISSION_DUPLICATED_409"));
    }

    @Test
    @DisplayName("delete · has children → 409")
    @SuppressWarnings("unchecked")
    void delete_hasChildren_409() {
        SysMenuEntity existing = new SysMenuEntity();
        existing.setId("M1");
        when(mapper.selectById("M1")).thenReturn(existing);
        when(mapper.selectCount(any(Wrapper.class))).thenReturn(2L);
        assertThatThrownBy(() -> service.delete("M1"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_MENU_HAS_CHILDREN_409"));
        verify(mapper, never()).deleteById(any(java.io.Serializable.class));
    }

    @Test
    @DisplayName("delete · has role grants → 409")
    @SuppressWarnings("unchecked")
    void delete_hasGrants_409() {
        SysMenuEntity existing = new SysMenuEntity();
        existing.setId("M1");
        when(mapper.selectById("M1")).thenReturn(existing);
        when(mapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(grantMapper.countGrantsByMenu("M1")).thenReturn(3L);
        assertThatThrownBy(() -> service.delete("M1"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_MENU_HAS_GRANTS_409"));
        verify(mapper, never()).deleteById(any(java.io.Serializable.class));
    }

    @Test
    @DisplayName("delete · happy · hard delete after both guards pass")
    @SuppressWarnings("unchecked")
    void delete_happy() {
        SysMenuEntity existing = new SysMenuEntity();
        existing.setId("M9");
        when(mapper.selectById("M9")).thenReturn(existing);
        when(mapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(grantMapper.countGrantsByMenu("M9")).thenReturn(0L);
        when(mapper.deleteById((java.io.Serializable) "M9")).thenReturn(1);
        service.delete("M9");
        verify(mapper, times(1)).deleteById((java.io.Serializable) "M9");
    }

    @Test
    @DisplayName("tree · orphans (parent gone) surface at root")
    @SuppressWarnings("unchecked")
    void tree_orphansSurfaceAtRoot() {
        SysMenuEntity root = new SysMenuEntity();
        root.setId("M1"); root.setTenantId("default"); root.setParentId(null);
        root.setTitle("Root"); root.setType("dir"); root.setSortOrder(10);
        SysMenuEntity orphan = new SysMenuEntity();
        orphan.setId("M99"); orphan.setTenantId("default"); orphan.setParentId("M_DEAD");
        orphan.setTitle("Orphan"); orphan.setType("menu"); orphan.setSortOrder(20);
        when(mapper.selectList(any(Wrapper.class))).thenReturn(List.of(root, orphan));
        var result = service.tree();
        assertThat(result).hasSize(2);
        assertThat(result.stream().map(n -> n.getId()))
                .containsExactlyInAnyOrder("M1", "M99");
    }
}
