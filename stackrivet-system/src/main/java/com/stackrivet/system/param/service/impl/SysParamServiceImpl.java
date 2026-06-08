package com.stackrivet.system.param.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import tools.jackson.databind.ObjectMapper;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.param.dto.ParamCreateRequest;
import com.stackrivet.system.param.dto.ParamQueryRequest;
import com.stackrivet.system.param.dto.ParamUpdateRequest;
import com.stackrivet.system.param.entity.SysParamEntity;
import com.stackrivet.system.param.mapper.SysParamMapper;
import com.stackrivet.system.param.service.SysParamService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;

@Service
public class SysParamServiceImpl implements SysParamService {

    private static final String VT_STRING  = "string";
    private static final String VT_NUMBER  = "number";
    private static final String VT_BOOLEAN = "boolean";
    private static final String VT_JSON    = "json";

    private final SysParamMapper mapper;
    private final ObjectMapper objectMapper;
    private final IdGenerator idGenerator;

    public SysParamServiceImpl(SysParamMapper mapper,
                               ObjectMapper objectMapper,
                               IdGenerator idGenerator) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public Page<SysParamEntity> page(ParamQueryRequest q) {
        Page<SysParamEntity> page = new Page<>(q.normalizedPage(), q.normalizedPageSize());
        LambdaQueryWrapper<SysParamEntity> w = Wrappers.lambdaQuery();
        if (StringUtils.hasText(q.keyword())) {
            w.and(x -> x.like(SysParamEntity::getParamKey, q.keyword())
                    .or().like(SysParamEntity::getRemark, q.keyword()));
        }
        if (StringUtils.hasText(q.valueType())) {
            w.eq(SysParamEntity::getValueType, q.valueType());
        }
        if (StringUtils.hasText(q.scope())) {
            w.eq(SysParamEntity::getScope, q.scope());
        }
        w.orderByAsc(SysParamEntity::getParamKey);
        return mapper.selectPage(page, w);
    }

    @Override
    public SysParamEntity getById(String id) {
        SysParamEntity e = mapper.selectById(id);
        if (e == null) {
            throw new BusinessException(ErrorCode.SYSTEM_PARAM_NOT_FOUND_404, id);
        }
        return e;
    }

    @Override
    @Transactional
    public SysParamEntity create(ParamCreateRequest r) {
        String valueType = StringUtils.hasText(r.valueType()) ? r.valueType() : VT_STRING;
        validateValue(valueType, r.value());

        // Tenant predicate added automatically by TenantLineInnerInterceptor.
        SysParamEntity existing = mapper.selectOne(
                Wrappers.<SysParamEntity>lambdaQuery()
                        .eq(SysParamEntity::getParamKey, r.key()));
        if (existing != null) {
            throw new BusinessException(ErrorCode.SYSTEM_PARAM_DUPLICATED_409, r.key());
        }

        SysParamEntity e = new SysParamEntity();
        e.setId(idGenerator.newId("P"));
        e.setTenantId(TenantContext.required());
        e.setParamKey(r.key());
        e.setValue(r.value());
        e.setValueType(valueType);
        e.setScope(StringUtils.hasText(r.scope()) ? r.scope() : "system");
        e.setEncrypted(r.encrypted() != null && r.encrypted());
        e.setRemark(r.remark());
        mapper.insert(e);
        return e;
    }

    @Override
    @Transactional
    public SysParamEntity update(String id, ParamUpdateRequest r) {
        SysParamEntity e = getById(id);

        // If either valueType or value is being updated, validate the *resulting* pair.
        String nextType = r.valueType() != null ? r.valueType() : e.getValueType();
        String nextValue = r.value() != null ? r.value() : e.getValue();
        if (r.valueType() != null || r.value() != null) {
            validateValue(nextType, nextValue);
        }

        if (r.value() != null)     e.setValue(r.value());
        if (r.valueType() != null) e.setValueType(r.valueType());
        if (r.scope() != null)     e.setScope(r.scope());
        if (r.encrypted() != null) e.setEncrypted(r.encrypted());
        if (r.remark() != null)    e.setRemark(r.remark());
        mapper.updateById(e);
        return e;
    }

    @Override
    @Transactional
    public void delete(String id) {
        SysParamEntity existing = mapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ErrorCode.SYSTEM_PARAM_NOT_FOUND_404, id);
        }
        mapper.deleteById(id);
    }

    /**
     * Validates {@code value} against {@code valueType}. Throws
     * {@code SYSTEM_PARAM_VALUE_INVALID_400} on failure.
     */
    void validateValue(String valueType, String value) {
        if (value == null) {
            throw new BusinessException(ErrorCode.SYSTEM_PARAM_VALUE_NULL_400);
        }
        switch (valueType) {
            case VT_STRING -> {
                // any non-null string passes
            }
            case VT_NUMBER -> {
                try {
                    new BigDecimal(value);
                } catch (NumberFormatException ex) {
                    throw new BusinessException(ErrorCode.SYSTEM_PARAM_VALUE_NOT_NUMBER_400, value);
                }
            }
            case VT_BOOLEAN -> {
                if (!"true".equals(value) && !"false".equals(value)) {
                    throw new BusinessException(ErrorCode.SYSTEM_PARAM_VALUE_NOT_BOOLEAN_400, value);
                }
            }
            case VT_JSON -> {
                try {
                    objectMapper.readTree(value);
                } catch (Exception ex) {
                    throw new BusinessException(ErrorCode.SYSTEM_PARAM_VALUE_NOT_JSON_400);
                }
            }
            default -> throw new BusinessException(ErrorCode.SYSTEM_PARAM_VALUE_UNKNOWN_TYPE_400, valueType);
        }
    }

}
