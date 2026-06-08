package com.stackrivet.system.menu.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.menu.dto.MenuCreateRequest;
import com.stackrivet.system.menu.dto.MenuQueryRequest;
import com.stackrivet.system.menu.dto.MenuUpdateRequest;
import com.stackrivet.system.menu.entity.SysMenuEntity;
import com.stackrivet.system.menu.mapper.SysMenuGrantMapper;
import com.stackrivet.system.menu.mapper.SysMenuMapper;
import com.stackrivet.system.menu.service.SysMenuService;
import com.stackrivet.system.menu.vo.MenuTreeNode;
import com.stackrivet.common.status.EntityStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class SysMenuServiceImpl implements SysMenuService {

    private final SysMenuMapper mapper;
    private final SysMenuGrantMapper grantMapper;
    private final IdGenerator idGenerator;

    public SysMenuServiceImpl(SysMenuMapper mapper,
                              SysMenuGrantMapper grantMapper,
                              IdGenerator idGenerator) {
        this.mapper = mapper;
        this.grantMapper = grantMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public Page<SysMenuEntity> page(MenuQueryRequest q) {
        Page<SysMenuEntity> page = new Page<>(q.normalizedPage(), q.normalizedPageSize());
        // Tenant predicate added automatically by TenantLineInnerInterceptor.
        LambdaQueryWrapper<SysMenuEntity> w = Wrappers.<SysMenuEntity>lambdaQuery();
        if (StringUtils.hasText(q.keyword())) {
            w.and(x -> x.like(SysMenuEntity::getTitle, q.keyword())
                    .or().like(SysMenuEntity::getPermission, q.keyword()));
        }
        if (StringUtils.hasText(q.type())) {
            w.eq(SysMenuEntity::getType, q.type());
        }
        if (StringUtils.hasText(q.status())) {
            w.eq(SysMenuEntity::getStatus, q.status());
        }
        w.orderByAsc(SysMenuEntity::getSortOrder).orderByAsc(SysMenuEntity::getCreatedAt);
        return mapper.selectPage(page, w);
    }

    @Override
    public List<SysMenuEntity> listAll() {
        // Tenant predicate added automatically by TenantLineInnerInterceptor.
        return mapper.selectList(Wrappers.<SysMenuEntity>lambdaQuery()
                .orderByAsc(SysMenuEntity::getSortOrder)
                .orderByAsc(SysMenuEntity::getCreatedAt));
    }

    @Override
    public List<MenuTreeNode> tree() {
        List<SysMenuEntity> all = listAll();
        Map<String, MenuTreeNode> byId = new LinkedHashMap<>();
        for (SysMenuEntity e : all) {
            byId.put(e.getId(), new MenuTreeNode(e));
        }
        List<MenuTreeNode> roots = new ArrayList<>();
        for (MenuTreeNode node : byId.values()) {
            String parentId = node.getParentId();
            if (!StringUtils.hasText(parentId)) {
                roots.add(node);
            } else {
                MenuTreeNode parent = byId.get(parentId);
                if (parent != null) {
                    parent.getChildren().add(node);
                } else {
                    // Orphan — surface at root so admin can fix it.
                    roots.add(node);
                }
            }
        }
        Comparator<MenuTreeNode> sib = Comparator
                .comparing(MenuTreeNode::getSortOrder, Comparator.nullsLast(Integer::compare))
                .thenComparing(MenuTreeNode::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
        byId.values().forEach(n -> n.getChildren().sort(sib));
        roots.sort(sib);
        return roots;
    }

    @Override
    public SysMenuEntity getById(String id) {
        SysMenuEntity e = mapper.selectById(id);
        if (e == null) {
            throw new BusinessException(ErrorCode.SYSTEM_MENU_NOT_FOUND_404, id);
        }
        return e;
    }

    @Override
    @Transactional
    public SysMenuEntity create(MenuCreateRequest r) {
        if (StringUtils.hasText(r.parentId())) {
            requireParentExists(r.parentId());
        }
        if (StringUtils.hasText(r.permission())) {
            requirePermissionUnique(r.permission(), null);
        }
        SysMenuEntity e = new SysMenuEntity();
        e.setId(idGenerator.newId("M"));
        e.setTenantId(TenantContext.required());
        e.setParentId(emptyToNull(r.parentId()));
        e.setType(r.type());
        e.setTitle(r.title());
        e.setPath(emptyToNull(r.path()));
        e.setComponent(emptyToNull(r.component()));
        e.setPermission(emptyToNull(r.permission()));
        e.setIcon(emptyToNull(r.icon()));
        e.setSortOrder(r.sortOrder() != null ? r.sortOrder() : 0);
        e.setVisible(r.visible() != null ? r.visible() : Boolean.TRUE);
        e.setStatus(StringUtils.hasText(r.status()) ? r.status() : EntityStatus.ACTIVE.code());
        mapper.insert(e);
        return e;
    }

    @Override
    @Transactional
    public SysMenuEntity update(String id, MenuUpdateRequest r) {
        SysMenuEntity e = getById(id);

        // Re-parent: "" → root; non-blank → cycle-check.
        if (r.parentId() != null) {
            String next = emptyToNull(r.parentId());
            if (next != null) {
                if (next.equals(id)) {
                    throw new BusinessException(ErrorCode.SYSTEM_MENU_PARENT_SELF_400, id);
                }
                requireParentExists(next);
                if (descendantsOf(id).contains(next)) {
                    throw new BusinessException(ErrorCode.SYSTEM_MENU_PARENT_CYCLE_400, id, next);
                }
            }
            e.setParentId(next);
        }
        if (r.type() != null)      e.setType(r.type());
        if (r.title() != null)     e.setTitle(r.title());
        if (r.path() != null)      e.setPath(emptyToNull(r.path()));
        if (r.component() != null) e.setComponent(emptyToNull(r.component()));
        if (r.permission() != null) {
            String nextPerm = emptyToNull(r.permission());
            if (nextPerm != null && !nextPerm.equals(e.getPermission())) {
                requirePermissionUnique(nextPerm, id);
            }
            e.setPermission(nextPerm);
        }
        if (r.icon() != null)      e.setIcon(emptyToNull(r.icon()));
        if (r.sortOrder() != null) e.setSortOrder(r.sortOrder());
        if (r.visible() != null)   e.setVisible(r.visible());
        if (r.status() != null)    e.setStatus(r.status());
        mapper.updateById(e);
        return e;
    }

    @Override
    @Transactional
    public void delete(String id) {
        SysMenuEntity existing = mapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ErrorCode.SYSTEM_MENU_NOT_FOUND_404, id);
        }
        Long childCount = mapper.selectCount(Wrappers.<SysMenuEntity>lambdaQuery()
                .eq(SysMenuEntity::getParentId, id));
        if (childCount != null && childCount > 0) {
            throw new BusinessException(ErrorCode.SYSTEM_MENU_HAS_CHILDREN_409, childCount);
        }
        long grantCount = grantMapper.countGrantsByMenu(id);
        if (grantCount > 0) {
            throw new BusinessException(ErrorCode.SYSTEM_MENU_HAS_GRANTS_409, grantCount);
        }
        mapper.deleteById(id);
    }

    // ---------------------------------------------------------------- helpers

    private void requireParentExists(String parentId) {
        SysMenuEntity p = mapper.selectById(parentId);
        if (p == null) {
            throw new BusinessException(ErrorCode.SYSTEM_MENU_PARENT_NOT_FOUND_404, parentId);
        }
    }

    private void requirePermissionUnique(String permission, String excludeId) {
        // Tenant predicate added automatically by TenantLineInnerInterceptor.
        SysMenuEntity existing = mapper.selectOne(Wrappers.<SysMenuEntity>lambdaQuery()
                .eq(SysMenuEntity::getPermission, permission));
        if (existing != null && (excludeId == null || !existing.getId().equals(excludeId))) {
            throw new BusinessException(ErrorCode.SYSTEM_MENU_PERMISSION_DUPLICATED_409, permission);
        }
    }

    private Set<String> descendantsOf(String id) {
        Map<String, List<String>> childrenByParent = new HashMap<>();
        for (SysMenuEntity e : listAll()) {
            childrenByParent.computeIfAbsent(e.getParentId(), k -> new ArrayList<>()).add(e.getId());
        }
        Set<String> out = new HashSet<>();
        List<String> stack = new ArrayList<>();
        stack.add(id);
        while (!stack.isEmpty()) {
            String cur = stack.remove(stack.size() - 1);
            List<String> kids = childrenByParent.get(cur);
            if (kids == null) continue;
            for (String k : kids) {
                if (out.add(k)) stack.add(k);
            }
        }
        return out;
    }

    private static String emptyToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }
}
