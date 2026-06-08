package com.stackrivet.system.dict.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.system.dict.dto.DictTypeCreateRequest;
import com.stackrivet.system.dict.dto.DictTypeQueryRequest;
import com.stackrivet.system.dict.dto.DictTypeUpdateRequest;
import com.stackrivet.system.dict.entity.SysDictTypeEntity;

public interface SysDictTypeService {

    Page<SysDictTypeEntity> page(DictTypeQueryRequest query);

    SysDictTypeEntity getById(String id);

    SysDictTypeEntity create(DictTypeCreateRequest request);

    SysDictTypeEntity update(String id, DictTypeUpdateRequest request);

    void delete(String id);
}
