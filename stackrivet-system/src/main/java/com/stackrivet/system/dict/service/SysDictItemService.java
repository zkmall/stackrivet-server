package com.stackrivet.system.dict.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.system.dict.dto.DictItemCreateRequest;
import com.stackrivet.system.dict.dto.DictItemQueryRequest;
import com.stackrivet.system.dict.dto.DictItemUpdateRequest;
import com.stackrivet.system.dict.entity.SysDictItemEntity;

public interface SysDictItemService {

    Page<SysDictItemEntity> page(String dictTypeId, DictItemQueryRequest query);

    SysDictItemEntity getById(String id);

    SysDictItemEntity create(String dictTypeId, DictItemCreateRequest request);

    SysDictItemEntity update(String id, DictItemUpdateRequest request);

    void delete(String id);
}
