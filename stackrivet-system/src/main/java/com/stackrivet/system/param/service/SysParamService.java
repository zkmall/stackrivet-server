package com.stackrivet.system.param.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.system.param.dto.ParamCreateRequest;
import com.stackrivet.system.param.dto.ParamQueryRequest;
import com.stackrivet.system.param.dto.ParamUpdateRequest;
import com.stackrivet.system.param.entity.SysParamEntity;

public interface SysParamService {

    Page<SysParamEntity> page(ParamQueryRequest query);

    SysParamEntity getById(String id);

    SysParamEntity create(ParamCreateRequest request);

    SysParamEntity update(String id, ParamUpdateRequest request);

    void delete(String id);
}
