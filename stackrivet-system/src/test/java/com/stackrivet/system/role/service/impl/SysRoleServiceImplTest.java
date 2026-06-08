package com.stackrivet.system.role.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.id.SnowflakeIdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.menu.entity.SysMenuEntity;
import com.stackrivet.system.menu.mapper.SysMenuMapper;
import com.stackrivet.system.role.dto.RoleCreateRequest;
import com.stackrivet.system.role.dto.RoleUpdateRequest;
import com.stackrivet.system.role.entity.SysRoleEntity;
import com.stackrivet.system.role.mapper.SysRoleMapper;
import com.stackrivet.system.role.mapper.SysRoleMenuMapper;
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
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SysRoleServiceImpl · CRUD invariants")
class SysRoleServiceImplTest {

    @Mock SysRoleMapper mapper;
    @Mock SysRoleMenuMapper roleMenuMapper;
    @Mock SysMenuMapper menuMapper;

    SysRoleServiceImpl service;

    @BeforeEach
    void setUp() {
        // multitenancy spec §1: every authenticated path sets TenantContext;
        // unit tests bypass JwtAuthFilter so they must seed it explicitly.
        TenantContext.set("default");
        service = new SysRoleServiceImpl(mapper, roleMenuMapper, menuMapper, new SnowflakeIdGenerator());
    }

    @AfterEach
    void cleanTenant() {
        TenantContext.clear();
    }

    /** A menu row that the tenant-scoped {@code selectBatchIds} would return for {@code id}. */
    private static SysMenuEntity menu(String id) {
        SysMenuEntity e = new SysMenuEntity();
        e.setId(id);
        return e;
    }

    @Test
    @DisplayName("getById · 404 on missing")
    void getById_404() {
        when(mapper.selectById("RX")).thenReturn(null);
        assertThatThrownBy(() -> service.getById("RX"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_ROLE_NOT_FOUND_404"));
    }

    @Test
    @DisplayName("create · duplicate code → 409 + no insert into role or role_menu")
    @SuppressWarnings("unchecked")
    void create_duplicate_409() {
        SysRoleEntity existing = new SysRoleEntity();
        existing.setCode("auditor");
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(existing);
        RoleCreateRequest r = new RoleCreateRequest(
                "auditor", "Audit Reader", null, null, List.of("M1", "M2"));
        assertThatThrownBy(() -> service.create(r))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_ROLE_DUPLICATED_409"));
        verify(mapper, never()).insert(any(SysRoleEntity.class));
        verify(roleMenuMapper, never()).insertGrant(any(), any());
    }

    @Test
    @DisplayName("create · happy path · R-prefix id, defaults applied, menu grants inserted")
    @SuppressWarnings("unchecked")
    void create_happy_defaults_inserts_menu_grants() {
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(null);
        when(mapper.insert(any(SysRoleEntity.class))).thenReturn(1);
        when(menuMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(menu("M1"), menu("M2"), menu("M3")));
        when(roleMenuMapper.insertGrant(any(), any())).thenReturn(1);
        RoleCreateRequest r = new RoleCreateRequest(
                "qa", "QA", null, null, List.of("M1", "M2", "M3"));
        SysRoleEntity result = service.create(r);
        ArgumentCaptor<SysRoleEntity> captor = ArgumentCaptor.forClass(SysRoleEntity.class);
        verify(mapper, times(1)).insert(captor.capture());
        SysRoleEntity inserted = captor.getValue();
        assertThat(inserted.getId()).startsWith("R").hasSize(32);
        assertThat(inserted.getTenantId()).isEqualTo("default");
        assertThat(inserted.getDataScope()).isEqualTo("self");
        assertThat(inserted.getStatus()).isEqualTo("active");
        verify(roleMenuMapper, times(1)).insertGrant(inserted.getId(), "M1");
        verify(roleMenuMapper, times(1)).insertGrant(inserted.getId(), "M2");
        verify(roleMenuMapper, times(1)).insertGrant(inserted.getId(), "M3");
        assertThat(result).isSameAs(inserted);
    }

    @Test
    @DisplayName("create · menuId from another tenant · 404, no role or grant insert")
    @SuppressWarnings("unchecked")
    void create_crossTenantMenuId_rejected() {
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(null);
        // "MX" lives in another tenant → only "M1" resolves under the tenant filter.
        when(menuMapper.selectBatchIds(anyCollection())).thenReturn(List.of(menu("M1")));
        RoleCreateRequest r = new RoleCreateRequest(
                "qa", "QA", null, null, List.of("M1", "MX"));
        assertThatThrownBy(() -> service.create(r))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_MENU_NOT_FOUND_404"));
        verify(mapper, never()).insert(any(SysRoleEntity.class));
        verify(roleMenuMapper, never()).insertGrant(any(), any());
    }

    @Test
    @DisplayName("create · empty menuIds · no role_menu insert")
    @SuppressWarnings("unchecked")
    void create_emptyMenuIds_noGrants() {
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(null);
        when(mapper.insert(any(SysRoleEntity.class))).thenReturn(1);
        RoleCreateRequest r = new RoleCreateRequest(
                "ops", "Operations", "dept", "active", List.of());
        service.create(r);
        verify(roleMenuMapper, never()).insertGrant(any(), any());
    }

    @Test
    @DisplayName("update · 404 on missing")
    void update_404() {
        when(mapper.selectById("RX")).thenReturn(null);
        RoleUpdateRequest r = new RoleUpdateRequest("NewName", null, null, null);
        assertThatThrownBy(() -> service.update("RX", r))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_ROLE_NOT_FOUND_404"));
    }

    @Test
    @DisplayName("update · null menuIds · grants untouched")
    void update_nullMenuIds_grantsUntouched() {
        SysRoleEntity existing = new SysRoleEntity();
        existing.setId("R1"); existing.setName("Old"); existing.setStatus("active");
        when(mapper.selectById("R1")).thenReturn(existing);
        when(mapper.updateById(any(SysRoleEntity.class))).thenReturn(1);
        RoleUpdateRequest r = new RoleUpdateRequest("New", null, null, null);
        service.update("R1", r);
        verify(roleMenuMapper, never()).deleteGrantsByRole(any());
        verify(roleMenuMapper, never()).insertGrant(any(), any());
        assertThat(existing.getName()).isEqualTo("New");
    }

    @Test
    @DisplayName("update · empty menuIds · all grants cleared, no re-insert")
    void update_emptyMenuIds_clearsAllGrants() {
        SysRoleEntity existing = new SysRoleEntity();
        existing.setId("R1");
        when(mapper.selectById("R1")).thenReturn(existing);
        when(mapper.updateById(any(SysRoleEntity.class))).thenReturn(1);
        when(roleMenuMapper.deleteGrantsByRole("R1")).thenReturn(3);
        RoleUpdateRequest r = new RoleUpdateRequest(null, null, null, List.of());
        service.update("R1", r);
        verify(roleMenuMapper, times(1)).deleteGrantsByRole("R1");
        verify(roleMenuMapper, never()).insertGrant(any(), any());
    }

    @Test
    @DisplayName("update · non-null menuIds · atomic replace (delete then insert)")
    void update_replacesMenuGrants() {
        SysRoleEntity existing = new SysRoleEntity();
        existing.setId("R1");
        when(mapper.selectById("R1")).thenReturn(existing);
        when(mapper.updateById(any(SysRoleEntity.class))).thenReturn(1);
        when(menuMapper.selectBatchIds(anyCollection())).thenReturn(List.of(menu("MA"), menu("MB")));
        when(roleMenuMapper.deleteGrantsByRole("R1")).thenReturn(5);
        when(roleMenuMapper.insertGrant(any(), any())).thenReturn(1);
        RoleUpdateRequest r = new RoleUpdateRequest(null, null, null, List.of("MA", "MB"));
        service.update("R1", r);
        verify(roleMenuMapper, times(1)).deleteGrantsByRole("R1");
        verify(roleMenuMapper, times(1)).insertGrant("R1", "MA");
        verify(roleMenuMapper, times(1)).insertGrant("R1", "MB");
    }

    @Test
    @DisplayName("update · menuId from another tenant · 404, grants not cleared")
    void update_crossTenantMenuId_rejected() {
        SysRoleEntity existing = new SysRoleEntity();
        existing.setId("R1");
        when(mapper.selectById("R1")).thenReturn(existing);
        when(mapper.updateById(any(SysRoleEntity.class))).thenReturn(1);
        // "MX" lives in another tenant → only "MA" resolves under the tenant filter.
        when(menuMapper.selectBatchIds(anyCollection())).thenReturn(List.of(menu("MA")));
        RoleUpdateRequest r = new RoleUpdateRequest(null, null, null, List.of("MA", "MX"));
        assertThatThrownBy(() -> service.update("R1", r))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_MENU_NOT_FOUND_404"));
        // Validation precedes the destructive replace, so existing grants survive.
        verify(roleMenuMapper, never()).deleteGrantsByRole(any());
        verify(roleMenuMapper, never()).insertGrant(any(), any());
    }

    @Test
    @DisplayName("delete · 404 on missing")
    void delete_404() {
        when(mapper.selectById("RX")).thenReturn(null);
        assertThatThrownBy(() -> service.delete("RX"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_ROLE_NOT_FOUND_404"));
    }

    @Test
    @DisplayName("delete · has-users guard → 409 + no row mutation")
    void delete_hasUsers_409() {
        SysRoleEntity existing = new SysRoleEntity();
        existing.setId("R1");
        when(mapper.selectById("R1")).thenReturn(existing);
        when(roleMenuMapper.countUsersByRole("R1")).thenReturn(2L);
        assertThatThrownBy(() -> service.delete("R1"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_ROLE_HAS_USERS_409"));
        verify(roleMenuMapper, never()).deleteGrantsByRole(any());
        verify(mapper, never()).deleteById(any(java.io.Serializable.class));
    }

    @Test
    @DisplayName("delete · happy · clears grants then soft-deletes")
    void delete_happy() {
        SysRoleEntity existing = new SysRoleEntity();
        existing.setId("R9");
        when(mapper.selectById("R9")).thenReturn(existing);
        when(roleMenuMapper.countUsersByRole("R9")).thenReturn(0L);
        when(roleMenuMapper.deleteGrantsByRole("R9")).thenReturn(4);
        when(mapper.deleteById((java.io.Serializable) "R9")).thenReturn(1);
        service.delete("R9");
        verify(roleMenuMapper, times(1)).deleteGrantsByRole("R9");
        verify(mapper, times(1)).deleteById((java.io.Serializable) "R9");
    }
}
