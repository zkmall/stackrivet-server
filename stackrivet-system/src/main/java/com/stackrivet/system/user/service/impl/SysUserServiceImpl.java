package com.stackrivet.system.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.common.web.PageR;
import com.stackrivet.system.role.entity.SysRoleEntity;
import com.stackrivet.system.role.mapper.SysRoleMapper;
import com.stackrivet.system.user.dto.UserCreateRequest;
import com.stackrivet.system.user.dto.UserQueryRequest;
import com.stackrivet.system.user.dto.UserUpdateRequest;
import com.stackrivet.system.user.entity.SysUserEntity;
import com.stackrivet.system.user.mapper.SysUserMapper;
import com.stackrivet.system.user.mapper.SysUserRoleMapper;
import com.stackrivet.system.user.service.SysUserService;
import com.stackrivet.system.user.vo.UserResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.stackrivet.common.status.EntityStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class SysUserServiceImpl implements SysUserService {

    private final SysUserMapper mapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleMapper roleMapper;
    private final PasswordEncoder passwordEncoder;
    private final IdGenerator idGenerator;

    /** Seed super-admin id (V20260601_002__seed_admin); protected from soft-delete. */
    private static final String SEED_SUPER_ADMIN_ID = "U000000001";

    public SysUserServiceImpl(SysUserMapper mapper,
                              SysUserRoleMapper userRoleMapper,
                              SysRoleMapper roleMapper,
                              PasswordEncoder passwordEncoder,
                              IdGenerator idGenerator) {
        this.mapper = mapper;
        this.userRoleMapper = userRoleMapper;
        this.roleMapper = roleMapper;
        this.passwordEncoder = passwordEncoder;
        this.idGenerator = idGenerator;
    }

    @Override
    public Page<SysUserEntity> page(UserQueryRequest q) {
        Page<SysUserEntity> page = new Page<>(q.normalizedPage(), q.normalizedPageSize());
        LambdaQueryWrapper<SysUserEntity> w = Wrappers.lambdaQuery();
        if (StringUtils.hasText(q.keyword())) {
            w.and(x -> x.like(SysUserEntity::getUsername, q.keyword())
                    .or().like(SysUserEntity::getNickname, q.keyword())
                    .or().like(SysUserEntity::getMobile,   q.keyword())
                    .or().like(SysUserEntity::getEmail,    q.keyword()));
        }
        if (StringUtils.hasText(q.deptId())) {
            w.eq(SysUserEntity::getDeptId, q.deptId());
        }
        if (StringUtils.hasText(q.status())) {
            w.eq(SysUserEntity::getStatus, q.status());
        }
        w.orderByDesc(SysUserEntity::getCreatedAt);
        return mapper.selectPage(page, w);
    }

    @Override
    public SysUserEntity getById(String id) {
        SysUserEntity e = mapper.selectById(id);
        if (e == null) {
            throw new BusinessException(ErrorCode.SYSTEM_USER_NOT_FOUND_404, id);
        }
        return e;
    }

    @Override
    public List<String> getRoleIds(String userId) {
        return userRoleMapper.selectRoleIds(userId);
    }

    @Override
    public PageR<UserResponse> pageResponses(UserQueryRequest query) {
        Page<SysUserEntity> p = page(query);
        Map<String, List<String>> grants = getRoleIdsByUserIds(
                p.getRecords().stream().map(SysUserEntity::getId).toList());
        return PageR.of(p.getRecords(), p.getTotal(), (int) p.getCurrent(), (int) p.getSize(),
                e -> UserResponse.from(e, grants.getOrDefault(e.getId(), List.of())));
    }

    /** One batched {@code IN (...)} query for a page of users, grouped to user_id -> [role_id]. */
    private Map<String, List<String>> getRoleIdsByUserIds(Collection<String> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        Map<String, List<String>> byUser = new LinkedHashMap<>();
        for (Map<String, Object> row : userRoleMapper.selectGrantsByUserIds(userIds)) {
            byUser.computeIfAbsent((String) row.get("user_id"), k -> new ArrayList<>())
                    .add((String) row.get("role_id"));
        }
        return byUser;
    }

    @Override
    @Transactional
    public SysUserEntity create(UserCreateRequest r) {
        SysUserEntity existing = mapper.selectOne(
                Wrappers.<SysUserEntity>lambdaQuery().eq(SysUserEntity::getUsername, r.username()));
        if (existing != null) {
            throw new BusinessException(ErrorCode.SYSTEM_USER_DUPLICATED_409, r.username());
        }
        // Every role must belong to the caller's tenant before any row is written.
        // The user_role junction has no tenant_id of its own (ADR-0001: stamped via
        // its parent), so the ownership check lives here in the service.
        requireRolesInTenant(r.roleIds());
        SysUserEntity e = new SysUserEntity();
        e.setId(idGenerator.newId("U"));
        e.setTenantId(TenantContext.required());
        e.setUsername(r.username());
        e.setNickname(r.nickname());
        e.setEmail(r.email());
        e.setMobile(r.mobile());
        e.setDeptId(r.deptId());
        e.setStatus(StringUtils.hasText(r.status()) ? r.status() : EntityStatus.ACTIVE.code());
        e.setPasswordHash(passwordEncoder.encode(r.password()));
        mapper.insert(e);
        if (r.roleIds() != null && !r.roleIds().isEmpty()) {
            for (String roleId : r.roleIds()) {
                userRoleMapper.insertGrant(e.getId(), roleId);
            }
        }
        return e;
    }

    @Override
    @Transactional
    public SysUserEntity update(String id, UserUpdateRequest r) {
        SysUserEntity e = getById(id);
        if (r.nickname() != null) e.setNickname(r.nickname());
        if (r.email() != null)    e.setEmail(r.email());
        if (r.mobile() != null)   e.setMobile(r.mobile());
        if (r.deptId() != null)   e.setDeptId(r.deptId());
        if (r.status() != null)   e.setStatus(r.status());
        mapper.updateById(e);
        if (r.roleIds() != null) {
            // Validate tenant ownership before clearing the existing grants, so a
            // cross-tenant role id cannot wipe the user's roles and then fail.
            requireRolesInTenant(r.roleIds());
            // Atomic replace: blank slate then re-insert (no-op for empty list).
            userRoleMapper.deleteGrantsByUser(id);
            for (String roleId : r.roleIds()) {
                userRoleMapper.insertGrant(id, roleId);
            }
        }
        return e;
    }

    /**
     * Verifies every supplied role id resolves within the caller's tenant. The
     * lookup goes through {@link SysRoleMapper} (a plain {@code BaseMapper}), so the
     * {@code TenantLineInnerInterceptor} appends {@code AND tenant_id = ?}; a role id
     * from another tenant does not resolve and is reported as not-found (404), the
     * same response as an id that does not exist. Empty/null is a no-op.
     */
    private void requireRolesInTenant(Collection<String> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return;
        }
        Set<String> distinct = new LinkedHashSet<>(roleIds);
        List<SysRoleEntity> found = roleMapper.selectBatchIds(distinct);
        if (found.size() == distinct.size()) {
            return;
        }
        Set<String> foundIds = found.stream().map(SysRoleEntity::getId).collect(Collectors.toSet());
        String missing = distinct.stream().filter(id -> !foundIds.contains(id)).findFirst().orElse("");
        throw new BusinessException(ErrorCode.SYSTEM_ROLE_NOT_FOUND_404, missing);
    }

    @Override
    @Transactional
    public void softDelete(String id) {
        if (SEED_SUPER_ADMIN_ID.equals(id)) {
            throw new BusinessException(ErrorCode.SYSTEM_USER_PROTECTED_409);
        }
        SysUserEntity existing = mapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ErrorCode.SYSTEM_USER_NOT_FOUND_404, id);
        }
        // Clear grants before soft-deleting so a future un-soft-delete cannot
        // silently re-activate stale role assignments.
        userRoleMapper.deleteGrantsByUser(id);
        mapper.deleteById(id);
    }

    @Override
    @Transactional
    public void resetPassword(String id, String newRawPassword) {
        SysUserEntity e = getById(id);
        e.setPasswordHash(passwordEncoder.encode(newRawPassword));
        mapper.updateById(e);
    }

}
