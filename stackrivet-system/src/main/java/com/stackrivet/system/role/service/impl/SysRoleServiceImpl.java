package com.stackrivet.system.role.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.common.web.PageR;
import com.stackrivet.system.role.dto.RoleCreateRequest;
import com.stackrivet.system.role.dto.RoleQueryRequest;
import com.stackrivet.system.role.dto.RoleUpdateRequest;
import com.stackrivet.system.menu.entity.SysMenuEntity;
import com.stackrivet.system.menu.mapper.SysMenuMapper;
import com.stackrivet.system.role.entity.SysRoleEntity;
import com.stackrivet.system.role.mapper.SysRoleMapper;
import com.stackrivet.system.role.mapper.SysRoleMenuMapper;
import com.stackrivet.system.role.service.SysRoleService;
import com.stackrivet.system.role.vo.RoleResponse;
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
public class SysRoleServiceImpl implements SysRoleService {

    private final SysRoleMapper mapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysMenuMapper menuMapper;
    private final IdGenerator idGenerator;

    public SysRoleServiceImpl(SysRoleMapper mapper,
                              SysRoleMenuMapper roleMenuMapper,
                              SysMenuMapper menuMapper,
                              IdGenerator idGenerator) {
        this.mapper = mapper;
        this.roleMenuMapper = roleMenuMapper;
        this.menuMapper = menuMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public Page<SysRoleEntity> page(RoleQueryRequest q) {
        Page<SysRoleEntity> page = new Page<>(q.normalizedPage(), q.normalizedPageSize());
        LambdaQueryWrapper<SysRoleEntity> w = Wrappers.lambdaQuery();
        if (StringUtils.hasText(q.keyword())) {
            w.and(x -> x.like(SysRoleEntity::getCode, q.keyword())
                    .or().like(SysRoleEntity::getName, q.keyword()));
        }
        if (StringUtils.hasText(q.status())) {
            w.eq(SysRoleEntity::getStatus, q.status());
        }
        w.orderByDesc(SysRoleEntity::getCreatedAt);
        return mapper.selectPage(page, w);
    }

    @Override
    public SysRoleEntity getById(String id) {
        SysRoleEntity e = mapper.selectById(id);
        if (e == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ROLE_NOT_FOUND_404, id);
        }
        return e;
    }

    @Override
    public List<String> getMenuIds(String roleId) {
        return roleMenuMapper.selectMenuIds(roleId);
    }

    @Override
    public PageR<RoleResponse> pageResponses(RoleQueryRequest query) {
        Page<SysRoleEntity> p = page(query);
        Map<String, List<String>> grants = getMenuIdsByRoleIds(
                p.getRecords().stream().map(SysRoleEntity::getId).toList());
        return PageR.of(p.getRecords(), p.getTotal(), (int) p.getCurrent(), (int) p.getSize(),
                e -> RoleResponse.from(e, grants.getOrDefault(e.getId(), List.of())));
    }

    /** One batched {@code IN (...)} query for a page of roles, grouped to role_id -> [menu_id]. */
    private Map<String, List<String>> getMenuIdsByRoleIds(Collection<String> roleIds) {
        if (roleIds.isEmpty()) {
            return Map.of();
        }
        Map<String, List<String>> byRole = new LinkedHashMap<>();
        for (Map<String, Object> row : roleMenuMapper.selectGrantsByRoleIds(roleIds)) {
            byRole.computeIfAbsent((String) row.get("role_id"), k -> new ArrayList<>())
                    .add((String) row.get("menu_id"));
        }
        return byRole;
    }

    @Override
    @Transactional
    public SysRoleEntity create(RoleCreateRequest r) {
        SysRoleEntity existing = mapper.selectOne(Wrappers.<SysRoleEntity>lambdaQuery()
                .eq(SysRoleEntity::getCode, r.code()));
        // No explicit tenant predicate needed: TenantLineInnerInterceptor adds
        // AND tenant_id = TenantContext.required() to every selectOne, so the
        // wrapper only carries the non-tenant filters.
        if (existing != null) {
            throw new BusinessException(ErrorCode.SYSTEM_ROLE_DUPLICATED_409, r.code());
        }
        // Every menu must belong to the caller's tenant before any row is written.
        // The role_menu junction has no tenant_id of its own (ADR-0001: stamped via
        // its parent), so the ownership check lives here in the service.
        requireMenusInTenant(r.menuIds());
        SysRoleEntity e = new SysRoleEntity();
        e.setId(idGenerator.newId("R"));
        e.setTenantId(TenantContext.required());
        e.setCode(r.code());
        e.setName(r.name());
        e.setDataScope(StringUtils.hasText(r.dataScope()) ? r.dataScope() : "self");
        e.setStatus(StringUtils.hasText(r.status()) ? r.status() : EntityStatus.ACTIVE.code());
        mapper.insert(e);
        if (r.menuIds() != null && !r.menuIds().isEmpty()) {
            for (String menuId : r.menuIds()) {
                roleMenuMapper.insertGrant(e.getId(), menuId);
            }
        }
        return e;
    }

    @Override
    @Transactional
    public SysRoleEntity update(String id, RoleUpdateRequest r) {
        SysRoleEntity e = getById(id);
        if (r.name() != null)      e.setName(r.name());
        if (r.dataScope() != null) e.setDataScope(r.dataScope());
        if (r.status() != null)    e.setStatus(r.status());
        mapper.updateById(e);
        if (r.menuIds() != null) {
            // Validate tenant ownership before clearing the existing grants, so a
            // cross-tenant menu id cannot wipe the role's grants and then fail.
            requireMenusInTenant(r.menuIds());
            // Atomic replace: blank slate then re-insert, all inside @Transactional.
            roleMenuMapper.deleteGrantsByRole(id);
            for (String menuId : r.menuIds()) {
                roleMenuMapper.insertGrant(id, menuId);
            }
        }
        return e;
    }

    /**
     * Verifies every supplied menu id resolves within the caller's tenant. The lookup
     * goes through {@link SysMenuMapper} (a plain {@code BaseMapper}), so the
     * {@code TenantLineInnerInterceptor} appends {@code AND tenant_id = ?}; a menu id
     * from another tenant does not resolve and is reported as not-found (404), the
     * same response as an id that does not exist. Empty/null is a no-op.
     */
    private void requireMenusInTenant(Collection<String> menuIds) {
        if (menuIds == null || menuIds.isEmpty()) {
            return;
        }
        Set<String> distinct = new LinkedHashSet<>(menuIds);
        List<SysMenuEntity> found = menuMapper.selectBatchIds(distinct);
        if (found.size() == distinct.size()) {
            return;
        }
        Set<String> foundIds = found.stream().map(SysMenuEntity::getId).collect(Collectors.toSet());
        String missing = distinct.stream().filter(id -> !foundIds.contains(id)).findFirst().orElse("");
        throw new BusinessException(ErrorCode.SYSTEM_MENU_NOT_FOUND_404, missing);
    }

    @Override
    @Transactional
    public void delete(String id) {
        SysRoleEntity existing = mapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ROLE_NOT_FOUND_404, id);
        }
        long userCount = roleMenuMapper.countUsersByRole(id);
        if (userCount > 0) {
            throw new BusinessException(ErrorCode.SYSTEM_ROLE_HAS_USERS_409, userCount);
        }
        roleMenuMapper.deleteGrantsByRole(id);
        mapper.deleteById(id);
    }
}
