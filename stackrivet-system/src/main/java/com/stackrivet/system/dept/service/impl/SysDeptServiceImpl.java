package com.stackrivet.system.dept.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.dept.dto.DeptCreateRequest;
import com.stackrivet.system.dept.dto.DeptUpdateRequest;
import com.stackrivet.system.dept.entity.SysDeptEntity;
import com.stackrivet.system.dept.mapper.SysDeptMapper;
import com.stackrivet.system.dept.service.SysDeptService;
import com.stackrivet.system.dept.vo.DeptTreeNode;
import org.springframework.jdbc.core.JdbcTemplate;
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
public class SysDeptServiceImpl implements SysDeptService {

    private static final String COUNT_USERS_IN_DEPT_SQL =
            "SELECT COUNT(*) FROM sr_sys_user WHERE dept_id = ? AND tenant_id = ? AND deleted = false";

    private final SysDeptMapper mapper;
    private final IdGenerator idGenerator;
    private final JdbcTemplate jdbc;

    public SysDeptServiceImpl(SysDeptMapper mapper, IdGenerator idGenerator, JdbcTemplate jdbc) {
        this.mapper = mapper;
        this.idGenerator = idGenerator;
        this.jdbc = jdbc;
    }

    @Override
    public List<SysDeptEntity> listAll() {
        // Tenant predicate added automatically by TenantLineInnerInterceptor.
        return mapper.selectList(Wrappers.<SysDeptEntity>lambdaQuery()
                .orderByAsc(SysDeptEntity::getSortOrder)
                .orderByAsc(SysDeptEntity::getCreatedAt));
    }

    @Override
    public List<DeptTreeNode> tree() {
        List<SysDeptEntity> all = listAll();
        Map<String, DeptTreeNode> byId = new LinkedHashMap<>();
        for (SysDeptEntity e : all) {
            byId.put(e.getId(), new DeptTreeNode(e));
        }
        List<DeptTreeNode> roots = new ArrayList<>();
        for (DeptTreeNode node : byId.values()) {
            String parentId = node.getParentId();
            if (!StringUtils.hasText(parentId)) {
                roots.add(node);
            } else {
                DeptTreeNode parent = byId.get(parentId);
                if (parent != null) {
                    parent.getChildren().add(node);
                } else {
                    // Orphaned (parent soft-deleted) — surface at root so the
                    // admin can fix it instead of hiding it.
                    roots.add(node);
                }
            }
        }
        // Sort children inside each parent (siblings) the same way as listAll.
        Comparator<DeptTreeNode> sib = Comparator
                .comparing(DeptTreeNode::getSortOrder, Comparator.nullsLast(Integer::compare))
                .thenComparing(DeptTreeNode::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
        byId.values().forEach(n -> n.getChildren().sort(sib));
        roots.sort(sib);
        return roots;
    }

    @Override
    public SysDeptEntity getById(String id) {
        SysDeptEntity e = mapper.selectById(id);
        if (e == null) {
            throw new BusinessException(ErrorCode.SYSTEM_DEPT_NOT_FOUND_404, id);
        }
        return e;
    }

    @Override
    @Transactional
    public SysDeptEntity create(DeptCreateRequest r) {
        if (StringUtils.hasText(r.parentId())) {
            requireParentExists(r.parentId());
        }
        if (StringUtils.hasText(r.code())) {
            requireCodeUnique(r.code(), null);
        }
        SysDeptEntity e = new SysDeptEntity();
        e.setId(idGenerator.newId("X"));
        e.setTenantId(TenantContext.required());
        e.setParentId(emptyToNull(r.parentId()));
        e.setName(r.name());
        e.setCode(emptyToNull(r.code()));
        e.setSortOrder(r.sortOrder() != null ? r.sortOrder() : 0);
        e.setStatus(StringUtils.hasText(r.status()) ? r.status() : EntityStatus.ACTIVE.code());
        mapper.insert(e);
        return e;
    }

    @Override
    @Transactional
    public SysDeptEntity update(String id, DeptUpdateRequest r) {
        SysDeptEntity e = getById(id);

        // Re-parent: parentId="" → move to root; non-blank → cycle-check
        if (r.parentId() != null) {
            String next = emptyToNull(r.parentId());
            if (next != null) {
                if (next.equals(id)) {
                    throw new BusinessException(ErrorCode.SYSTEM_DEPT_PARENT_SELF_400, id);
                }
                requireParentExists(next);
                if (descendantsOf(id).contains(next)) {
                    throw new BusinessException(ErrorCode.SYSTEM_DEPT_PARENT_CYCLE_400, id, next);
                }
            }
            e.setParentId(next);
        }
        if (r.name() != null)      e.setName(r.name());
        if (r.code() != null) {
            String nextCode = emptyToNull(r.code());
            if (nextCode != null && !nextCode.equals(e.getCode())) {
                requireCodeUnique(nextCode, id);
            }
            e.setCode(nextCode);
        }
        if (r.sortOrder() != null) e.setSortOrder(r.sortOrder());
        if (r.status() != null)    e.setStatus(r.status());
        mapper.updateById(e);
        return e;
    }

    @Override
    @Transactional
    public void delete(String id) {
        SysDeptEntity existing = mapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ErrorCode.SYSTEM_DEPT_NOT_FOUND_404, id);
        }
        Long childCount = mapper.selectCount(Wrappers.<SysDeptEntity>lambdaQuery()
                .eq(SysDeptEntity::getParentId, id));
        if (childCount != null && childCount > 0) {
            throw new BusinessException(ErrorCode.SYSTEM_DEPT_HAS_CHILDREN_409, childCount);
        }
        // Guard against orphaning users onto a deleted dept (which would corrupt their
        // dept/dept_tree data-scope). Mirrors the role-delete "users still assigned" guard.
        // Raw JdbcTemplate bypasses the MyBatis TenantLineInnerInterceptor, so the tenant
        // predicate must be supplied explicitly to keep the count tenant-scoped.
        Long userCount = jdbc.queryForObject(COUNT_USERS_IN_DEPT_SQL, Long.class, id, TenantContext.required());
        if (userCount != null && userCount > 0) {
            throw new BusinessException(ErrorCode.SYSTEM_DEPT_HAS_USERS_409, userCount);
        }
        mapper.deleteById(id);
    }

    // ---------------------------------------------------------------- helpers

    private void requireParentExists(String parentId) {
        SysDeptEntity p = mapper.selectById(parentId);
        if (p == null) {
            throw new BusinessException(ErrorCode.SYSTEM_DEPT_PARENT_NOT_FOUND_404, parentId);
        }
    }

    private void requireCodeUnique(String code, String excludeId) {
        // Tenant predicate added automatically by TenantLineInnerInterceptor.
        SysDeptEntity existing = mapper.selectOne(Wrappers.<SysDeptEntity>lambdaQuery()
                .eq(SysDeptEntity::getCode, code));
        if (existing != null && (excludeId == null || !existing.getId().equals(excludeId))) {
            throw new BusinessException(ErrorCode.SYSTEM_DEPT_DUPLICATED_409, code);
        }
    }

    /**
     * Depth-first traversal over the dept forest starting from {@code id},
     * returning every descendant id. Used by the cycle check on update.
     */
    private Set<String> descendantsOf(String id) {
        Map<String, List<String>> childrenByParent = new HashMap<>();
        for (SysDeptEntity e : listAll()) {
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
