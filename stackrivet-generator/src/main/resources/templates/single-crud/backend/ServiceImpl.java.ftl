package ${packageName}.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.id.IdGenerator;
<#if hasTenantId>
import com.stackrivet.common.tenant.TenantContext;
</#if>
import ${packageName}.dto.${className}CreateRequest;
import ${packageName}.dto.${className}QueryRequest;
import ${packageName}.dto.${className}UpdateRequest;
import ${packageName}.entity.${className}Entity;
import ${packageName}.mapper.${className}Mapper;
import ${packageName}.service.${className}Service;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Generated service impl for ${tableComment} (template single-crud ${templateVersion}). */
@Service
public class ${className}ServiceImpl implements ${className}Service {

    private final ${className}Mapper mapper;
    private final IdGenerator idGenerator;

    public ${className}ServiceImpl(${className}Mapper mapper, IdGenerator idGenerator) {
        this.mapper = mapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public Page<${className}Entity> page(${className}QueryRequest query) {
        Page<${className}Entity> page = new Page<>(query.normalizedPage(), query.normalizedPageSize());
        LambdaQueryWrapper<${className}Entity> w = Wrappers.lambdaQuery();
<#list queryColumns as c>
        if (query.${c.fieldName}() != null) {
<#if c.queryType == "like">
            w.like(${className}Entity::get${c.capField}, query.${c.fieldName}());
<#else>
            w.eq(${className}Entity::get${c.capField}, query.${c.fieldName}());
</#if>
        }
</#list>
        return mapper.selectPage(page, w);
    }

    @Override
    public ${className}Entity getById(String id) {
        ${className}Entity e = mapper.selectById(id);
        if (e == null) {
            throw new BusinessException(ErrorCode.GENERATED_ENTITY_NOT_FOUND_404, "${className}", id);
        }
        return e;
    }

    @Override
    @Transactional
    public ${className}Entity create(${className}CreateRequest request) {
        ${className}Entity e = new ${className}Entity();
        e.set${idColumn.capField}(idGenerator.newId("${idPrefix}"));
<#if hasTenantId>
        e.setTenantId(TenantContext.required());
</#if>
<#list formColumns as c>
        e.set${c.capField}(request.${c.fieldName}());
</#list>
        mapper.insert(e);
        return e;
    }

    @Override
    @Transactional
    public ${className}Entity update(String id, ${className}UpdateRequest request) {
        ${className}Entity e = getById(id);
<#list formColumns as c>
        if (request.${c.fieldName}() != null) {
            e.set${c.capField}(request.${c.fieldName}());
        }
</#list>
        mapper.updateById(e);
        return e;
    }

    @Override
    @Transactional
    public void delete(String id) {
        if (mapper.selectById(id) == null) {
            throw new BusinessException(ErrorCode.GENERATED_ENTITY_NOT_FOUND_404, "${className}", id);
        }
        mapper.deleteById(id);
    }
}
