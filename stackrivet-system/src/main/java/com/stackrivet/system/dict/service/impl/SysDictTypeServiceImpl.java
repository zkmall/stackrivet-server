package com.stackrivet.system.dict.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.dict.dto.DictTypeCreateRequest;
import com.stackrivet.system.dict.dto.DictTypeQueryRequest;
import com.stackrivet.system.dict.dto.DictTypeUpdateRequest;
import com.stackrivet.system.dict.entity.SysDictItemEntity;
import com.stackrivet.system.dict.entity.SysDictTypeEntity;
import com.stackrivet.system.dict.mapper.SysDictItemMapper;
import com.stackrivet.system.dict.mapper.SysDictTypeMapper;
import com.stackrivet.system.dict.service.SysDictTypeService;
import com.stackrivet.common.status.EntityStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class SysDictTypeServiceImpl implements SysDictTypeService {

    private final SysDictTypeMapper typeMapper;
    private final SysDictItemMapper itemMapper;
    private final IdGenerator idGenerator;

    public SysDictTypeServiceImpl(SysDictTypeMapper typeMapper,
                                  SysDictItemMapper itemMapper,
                                  IdGenerator idGenerator) {
        this.typeMapper = typeMapper;
        this.itemMapper = itemMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public Page<SysDictTypeEntity> page(DictTypeQueryRequest q) {
        Page<SysDictTypeEntity> page = new Page<>(q.normalizedPage(), q.normalizedPageSize());
        LambdaQueryWrapper<SysDictTypeEntity> w = Wrappers.lambdaQuery();
        if (StringUtils.hasText(q.keyword())) {
            w.and(x -> x.like(SysDictTypeEntity::getCode, q.keyword())
                    .or().like(SysDictTypeEntity::getName, q.keyword()));
        }
        if (StringUtils.hasText(q.status())) {
            w.eq(SysDictTypeEntity::getStatus, q.status());
        }
        w.orderByDesc(SysDictTypeEntity::getCreatedAt);
        return typeMapper.selectPage(page, w);
    }

    @Override
    public SysDictTypeEntity getById(String id) {
        SysDictTypeEntity e = typeMapper.selectById(id);
        if (e == null) {
            throw new BusinessException(ErrorCode.SYSTEM_DICT_TYPE_NOT_FOUND_404, id);
        }
        return e;
    }

    @Override
    @Transactional
    public SysDictTypeEntity create(DictTypeCreateRequest r) {
        // Tenant predicate added automatically by TenantLineInnerInterceptor.
        SysDictTypeEntity existing = typeMapper.selectOne(
                Wrappers.<SysDictTypeEntity>lambdaQuery()
                        .eq(SysDictTypeEntity::getCode, r.code()));
        if (existing != null) {
            throw new BusinessException(ErrorCode.SYSTEM_DICT_TYPE_DUPLICATED_409, r.code());
        }
        SysDictTypeEntity e = new SysDictTypeEntity();
        e.setId(idGenerator.newId("D"));
        e.setTenantId(TenantContext.required());
        e.setCode(r.code());
        e.setName(r.name());
        e.setStatus(StringUtils.hasText(r.status()) ? r.status() : EntityStatus.ACTIVE.code());
        e.setRemark(r.remark());
        typeMapper.insert(e);
        return e;
    }

    @Override
    @Transactional
    public SysDictTypeEntity update(String id, DictTypeUpdateRequest r) {
        SysDictTypeEntity e = getById(id);
        if (r.name() != null)   e.setName(r.name());
        if (r.status() != null) e.setStatus(r.status());
        if (r.remark() != null) e.setRemark(r.remark());
        typeMapper.updateById(e);
        return e;
    }

    @Override
    @Transactional
    public void delete(String id) {
        // Verify existence first so the audit trail records a 404 (not a silent
        // no-op) when the id is wrong.
        SysDictTypeEntity existing = typeMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ErrorCode.SYSTEM_DICT_TYPE_NOT_FOUND_404, id);
        }
        Long itemCount = itemMapper.selectCount(
                Wrappers.<SysDictItemEntity>lambdaQuery()
                        .eq(SysDictItemEntity::getDictTypeId, id));
        if (itemCount != null && itemCount > 0) {
            throw new BusinessException(ErrorCode.SYSTEM_DICT_TYPE_HAS_ITEMS_409, itemCount);
        }
        typeMapper.deleteById(id);
    }

}
