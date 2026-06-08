package com.stackrivet.system.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.id.SnowflakeIdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.role.entity.SysRoleEntity;
import com.stackrivet.system.role.mapper.SysRoleMapper;
import com.stackrivet.system.user.dto.UserCreateRequest;
import com.stackrivet.system.user.dto.UserUpdateRequest;
import com.stackrivet.system.user.entity.SysUserEntity;
import com.stackrivet.system.user.mapper.SysUserMapper;
import com.stackrivet.system.user.mapper.SysUserRoleMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;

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
@DisplayName("SysUserServiceImpl · role-grant invariants")
class SysUserServiceImplTest {

    @Mock SysUserMapper mapper;
    @Mock SysUserRoleMapper userRoleMapper;
    @Mock SysRoleMapper roleMapper;

    SysUserServiceImpl service;

    @BeforeEach
    @SuppressWarnings("deprecation")
    void setUp() {
        // multitenancy spec §1: every authenticated path sets TenantContext.
        TenantContext.set("default");
        service = new SysUserServiceImpl(mapper, userRoleMapper, roleMapper,
                NoOpPasswordEncoder.getInstance(), new SnowflakeIdGenerator());
    }

    @AfterEach
    void cleanTenant() {
        TenantContext.clear();
    }

    /** A role row that the tenant-scoped {@code selectBatchIds} would return for {@code id}. */
    private static SysRoleEntity role(String id) {
        SysRoleEntity e = new SysRoleEntity();
        e.setId(id);
        return e;
    }

    private UserCreateRequest createReq(List<String> roleIds) {
        return new UserCreateRequest("alice", "secret123", "Alice",
                "alice@x.test", "+14155550100", null, null, roleIds);
    }

    private UserUpdateRequest updateReq(List<String> roleIds) {
        return new UserUpdateRequest(null, null, null, null, null, roleIds);
    }

    // -------------------------------------------------------------- create

    @Test
    @DisplayName("create · with roleIds · inserts grants after user insert")
    @SuppressWarnings("unchecked")
    void create_withRoleIds_insertsGrantsAfterUserInsert() {
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(null);
        when(mapper.insert(any(SysUserEntity.class))).thenReturn(1);
        when(roleMapper.selectBatchIds(anyCollection())).thenReturn(List.of(role("R1"), role("R2")));
        when(userRoleMapper.insertGrant(any(), any())).thenReturn(1);
        SysUserEntity created = service.create(createReq(List.of("R1", "R2")));
        assertThat(created.getId()).startsWith("U").hasSize(32);
        verify(userRoleMapper, times(1)).insertGrant(created.getId(), "R1");
        verify(userRoleMapper, times(1)).insertGrant(created.getId(), "R2");
    }

    @Test
    @DisplayName("create · roleId from another tenant · 404, no user or grant insert")
    @SuppressWarnings("unchecked")
    void create_crossTenantRoleId_rejected() {
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(null);
        // "RX" lives in another tenant, so the tenant-scoped selectBatchIds returns only "R1".
        when(roleMapper.selectBatchIds(anyCollection())).thenReturn(List.of(role("R1")));
        assertThatThrownBy(() -> service.create(createReq(List.of("R1", "RX"))))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_ROLE_NOT_FOUND_404"));
        verify(mapper, never()).insert(any(SysUserEntity.class));
        verify(userRoleMapper, never()).insertGrant(any(), any());
    }

    @Test
    @DisplayName("create · null roleIds · skips grant inserts")
    @SuppressWarnings("unchecked")
    void create_nullRoleIds_skipsGrants() {
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(null);
        when(mapper.insert(any(SysUserEntity.class))).thenReturn(1);
        service.create(createReq(null));
        verify(userRoleMapper, never()).insertGrant(any(), any());
    }

    @Test
    @DisplayName("create · empty roleIds · skips grant inserts")
    @SuppressWarnings("unchecked")
    void create_emptyRoleIds_skipsGrants() {
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(null);
        when(mapper.insert(any(SysUserEntity.class))).thenReturn(1);
        service.create(createReq(List.of()));
        verify(userRoleMapper, never()).insertGrant(any(), any());
    }

    // -------------------------------------------------------------- update

    @Test
    @DisplayName("update · null roleIds · leaves grants untouched")
    void update_nullRoleIds_leavesGrantsUntouched() {
        SysUserEntity existing = new SysUserEntity();
        existing.setId("U1"); existing.setUsername("u1");
        when(mapper.selectById("U1")).thenReturn(existing);
        when(mapper.updateById(any(SysUserEntity.class))).thenReturn(1);
        service.update("U1", updateReq(null));
        verify(userRoleMapper, never()).deleteGrantsByUser(any());
        verify(userRoleMapper, never()).insertGrant(any(), any());
    }

    @Test
    @DisplayName("update · empty roleIds · clears all grants")
    void update_emptyRoleIds_clearsAllGrants() {
        SysUserEntity existing = new SysUserEntity();
        existing.setId("U1");
        when(mapper.selectById("U1")).thenReturn(existing);
        when(mapper.updateById(any(SysUserEntity.class))).thenReturn(1);
        when(userRoleMapper.deleteGrantsByUser("U1")).thenReturn(2);
        service.update("U1", updateReq(List.of()));
        verify(userRoleMapper, times(1)).deleteGrantsByUser("U1");
        verify(userRoleMapper, never()).insertGrant(any(), any());
    }

    @Test
    @DisplayName("update · non-empty roleIds · atomic replace")
    void update_nonEmptyRoleIds_atomicReplace() {
        SysUserEntity existing = new SysUserEntity();
        existing.setId("U1");
        when(mapper.selectById("U1")).thenReturn(existing);
        when(mapper.updateById(any(SysUserEntity.class))).thenReturn(1);
        when(roleMapper.selectBatchIds(anyCollection())).thenReturn(List.of(role("RA"), role("RB")));
        when(userRoleMapper.deleteGrantsByUser("U1")).thenReturn(3);
        when(userRoleMapper.insertGrant(any(), any())).thenReturn(1);
        service.update("U1", updateReq(List.of("RA", "RB")));
        verify(userRoleMapper, times(1)).deleteGrantsByUser("U1");
        verify(userRoleMapper, times(1)).insertGrant("U1", "RA");
        verify(userRoleMapper, times(1)).insertGrant("U1", "RB");
    }

    @Test
    @DisplayName("update · roleId from another tenant · 404, grants not cleared")
    void update_crossTenantRoleId_rejected() {
        SysUserEntity existing = new SysUserEntity();
        existing.setId("U1");
        when(mapper.selectById("U1")).thenReturn(existing);
        when(mapper.updateById(any(SysUserEntity.class))).thenReturn(1);
        // "RX" lives in another tenant → only "RA" resolves under the tenant filter.
        when(roleMapper.selectBatchIds(anyCollection())).thenReturn(List.of(role("RA")));
        assertThatThrownBy(() -> service.update("U1", updateReq(List.of("RA", "RX"))))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_ROLE_NOT_FOUND_404"));
        // Validation precedes the destructive replace, so existing grants survive.
        verify(userRoleMapper, never()).deleteGrantsByUser(any());
        verify(userRoleMapper, never()).insertGrant(any(), any());
    }

    // -------------------------------------------------------------- delete

    @Test
    @DisplayName("softDelete · clears grants before user delete")
    @SuppressWarnings("unchecked")
    void softDelete_clearsGrantsFirst() {
        SysUserEntity existing = new SysUserEntity();
        existing.setId("U9");
        when(mapper.selectById("U9")).thenReturn(existing);
        when(userRoleMapper.deleteGrantsByUser("U9")).thenReturn(2);
        when(mapper.deleteById((java.io.Serializable) "U9")).thenReturn(1);
        service.softDelete("U9");
        verify(userRoleMapper, times(1)).deleteGrantsByUser("U9");
        verify(mapper, times(1)).deleteById((java.io.Serializable) "U9");
    }

    @Test
    @DisplayName("softDelete · refuses bootstrap admin (U000000001)")
    void softDelete_protectedAdmin_409() {
        assertThatThrownBy(() -> service.softDelete("U000000001"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_USER_PROTECTED_409"));
        verify(userRoleMapper, never()).deleteGrantsByUser(any());
    }

    // -------------------------------------------------------------- getRoleIds

    @Test
    @DisplayName("getRoleIds · delegates to user-role mapper")
    void getRoleIds_delegates() {
        when(userRoleMapper.selectRoleIds("U1")).thenReturn(List.of("R000000001", "R000000002"));
        assertThat(service.getRoleIds("U1")).containsExactly("R000000001", "R000000002");
    }
}
