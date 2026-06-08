package com.stackrivet.system.dict.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.system.dict.dto.DictItemCreateRequest;
import com.stackrivet.system.dict.dto.DictItemQueryRequest;
import com.stackrivet.system.dict.dto.DictItemUpdateRequest;
import com.stackrivet.system.dict.entity.SysDictItemEntity;
import com.stackrivet.system.dict.entity.SysDictTypeEntity;
import com.stackrivet.system.dict.mapper.SysDictItemMapper;
import com.stackrivet.system.dict.mapper.SysDictTypeMapper;
import com.stackrivet.system.dict.service.SysDictItemService;
import com.stackrivet.common.status.EntityStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class SysDictItemServiceImpl implements SysDictItemService {

    private static final int SORT_STEP = 10;

    private final SysDictItemMapper itemMapper;
    private final SysDictTypeMapper typeMapper;
    private final IdGenerator idGenerator;

    public SysDictItemServiceImpl(SysDictItemMapper itemMapper,
                                  SysDictTypeMapper typeMapper,
                                  IdGenerator idGenerator) {
        this.itemMapper = itemMapper;
        this.typeMapper = typeMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public Page<SysDictItemEntity> page(String dictTypeId, DictItemQueryRequest q) {
        requireTypeExists(dictTypeId);
        Page<SysDictItemEntity> page = new Page<>(q.normalizedPage(), q.normalizedPageSize());
        LambdaQueryWrapper<SysDictItemEntity> w = Wrappers.<SysDictItemEntity>lambdaQuery()
                .eq(SysDictItemEntity::getDictTypeId, dictTypeId);
        if (StringUtils.hasText(q.status())) {
            w.eq(SysDictItemEntity::getStatus, q.status());
        }
        w.orderByAsc(SysDictItemEntity::getSortOrder)
                .orderByAsc(SysDictItemEntity::getCreatedAt);
        return itemMapper.selectPage(page, w);
    }

    @Override
    public SysDictItemEntity getById(String id) {
        SysDictItemEntity e = itemMapper.selectById(id);
        // sr_sys_dict_item is un-tenanted (tenant-interceptor-ignored, see MybatisPlusConfig),
        // so selectById can return an item from ANY tenant. Authorize it through its
        // tenant-stamped parent: typeMapper.selectById IS tenant-filtered, so a parent dict
        // type in another tenant resolves to null and the item reads as not-found — closing
        // cross-tenant read/update/delete by id, with no existence leak (404, not 403).
        if (e == null || typeMapper.selectById(e.getDictTypeId()) == null) {
            throw new BusinessException(ErrorCode.SYSTEM_DICT_ITEM_NOT_FOUND_404, id);
        }
        return e;
    }

    @Override
    @Transactional
    public SysDictItemEntity create(String dictTypeId, DictItemCreateRequest r) {
        requireTypeExists(dictTypeId);
        SysDictItemEntity existing = itemMapper.selectOne(
                Wrappers.<SysDictItemEntity>lambdaQuery()
                        .eq(SysDictItemEntity::getDictTypeId, dictTypeId)
                        .eq(SysDictItemEntity::getValue, r.value()));
        if (existing != null) {
            throw new BusinessException(ErrorCode.SYSTEM_DICT_ITEM_DUPLICATED_409, r.value());
        }
        SysDictItemEntity e = new SysDictItemEntity();
        e.setId(idGenerator.newId("I"));
        e.setDictTypeId(dictTypeId);
        e.setLabel(r.label());
        e.setValue(r.value());
        e.setColor(r.color());
        e.setSortOrder(r.sortOrder() != null ? r.sortOrder() : nextSortOrder(dictTypeId));
        e.setStatus(StringUtils.hasText(r.status()) ? r.status() : EntityStatus.ACTIVE.code());
        itemMapper.insert(e);
        return e;
    }

    @Override
    @Transactional
    public SysDictItemEntity update(String id, DictItemUpdateRequest r) {
        SysDictItemEntity e = getById(id);
        if (r.label() != null)     e.setLabel(r.label());
        if (r.color() != null)     e.setColor(r.color());
        if (r.sortOrder() != null) e.setSortOrder(r.sortOrder());
        if (r.status() != null)    e.setStatus(r.status());
        itemMapper.updateById(e);
        return e;
    }

    @Override
    @Transactional
    public void delete(String id) {
        getById(id); // tenant-guarded existence check via the parent type (cross-tenant id → 404)
        itemMapper.deleteById(id);
    }

    private void requireTypeExists(String dictTypeId) {
        SysDictTypeEntity type = typeMapper.selectById(dictTypeId);
        if (type == null) {
            throw new BusinessException(ErrorCode.SYSTEM_DICT_TYPE_NOT_FOUND_404, dictTypeId);
        }
    }

    /** Append-at-end default: max(sort_order) + 10. */
    private int nextSortOrder(String dictTypeId) {
        SysDictItemEntity max = itemMapper.selectOne(
                Wrappers.<SysDictItemEntity>lambdaQuery()
                        .eq(SysDictItemEntity::getDictTypeId, dictTypeId)
                        .orderByDesc(SysDictItemEntity::getSortOrder)
                        .last("LIMIT 1"));
        if (max == null || max.getSortOrder() == null) {
            return SORT_STEP;
        }
        return max.getSortOrder() + SORT_STEP;
    }

}
