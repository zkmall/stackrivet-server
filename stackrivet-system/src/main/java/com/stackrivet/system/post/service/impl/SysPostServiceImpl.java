package com.stackrivet.system.post.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.post.dto.PostCreateRequest;
import com.stackrivet.system.post.dto.PostQueryRequest;
import com.stackrivet.system.post.dto.PostUpdateRequest;
import com.stackrivet.system.post.entity.SysPostEntity;
import com.stackrivet.system.post.mapper.SysPostMapper;
import com.stackrivet.system.post.service.SysPostService;
import com.stackrivet.common.status.EntityStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class SysPostServiceImpl implements SysPostService {

    private final SysPostMapper mapper;
    private final IdGenerator idGenerator;

    public SysPostServiceImpl(SysPostMapper mapper, IdGenerator idGenerator) {
        this.mapper = mapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public Page<SysPostEntity> page(PostQueryRequest q) {
        Page<SysPostEntity> page = new Page<>(q.normalizedPage(), q.normalizedPageSize());
        LambdaQueryWrapper<SysPostEntity> w = Wrappers.lambdaQuery();
        if (StringUtils.hasText(q.keyword())) {
            w.and(x -> x.like(SysPostEntity::getCode, q.keyword())
                    .or().like(SysPostEntity::getName, q.keyword()));
        }
        if (StringUtils.hasText(q.status())) {
            w.eq(SysPostEntity::getStatus, q.status());
        }
        w.orderByAsc(SysPostEntity::getSortOrder).orderByAsc(SysPostEntity::getCreatedAt);
        return mapper.selectPage(page, w);
    }

    @Override
    public SysPostEntity getById(String id) {
        SysPostEntity e = mapper.selectById(id);
        if (e == null) {
            throw new BusinessException(ErrorCode.SYSTEM_POST_NOT_FOUND_404, id);
        }
        return e;
    }

    @Override
    @Transactional
    public SysPostEntity create(PostCreateRequest r) {
        // Tenant predicate added automatically by TenantLineInnerInterceptor.
        SysPostEntity existing = mapper.selectOne(Wrappers.<SysPostEntity>lambdaQuery()
                .eq(SysPostEntity::getCode, r.code()));
        if (existing != null) {
            throw new BusinessException(ErrorCode.SYSTEM_POST_DUPLICATED_409, r.code());
        }
        SysPostEntity e = new SysPostEntity();
        e.setId(idGenerator.newId("J"));
        e.setTenantId(TenantContext.required());
        e.setCode(r.code());
        e.setName(r.name());
        e.setSortOrder(r.sortOrder() != null ? r.sortOrder() : 0);
        e.setStatus(StringUtils.hasText(r.status()) ? r.status() : EntityStatus.ACTIVE.code());
        mapper.insert(e);
        return e;
    }

    @Override
    @Transactional
    public SysPostEntity update(String id, PostUpdateRequest r) {
        SysPostEntity e = getById(id);
        if (r.name() != null)      e.setName(r.name());
        if (r.sortOrder() != null) e.setSortOrder(r.sortOrder());
        if (r.status() != null)    e.setStatus(r.status());
        mapper.updateById(e);
        return e;
    }

    @Override
    @Transactional
    public void delete(String id) {
        SysPostEntity existing = mapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ErrorCode.SYSTEM_POST_NOT_FOUND_404, id);
        }
        mapper.deleteById(id);
    }

}
