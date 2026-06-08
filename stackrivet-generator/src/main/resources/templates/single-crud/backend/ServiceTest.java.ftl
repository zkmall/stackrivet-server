package ${packageName}.service;

import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.id.IdGenerator;
<#if hasTenantId>
import com.stackrivet.common.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
</#if>
import ${packageName}.dto.${className}CreateRequest;
import ${packageName}.entity.${className}Entity;
import ${packageName}.mapper.${className}Mapper;
import ${packageName}.service.impl.${className}ServiceImpl;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Generated baseline test for ${tableComment} (template single-crud ${templateVersion}). */
class ${className}ServiceTest {

    private final ${className}Mapper mapper = mock(${className}Mapper.class);
    private final IdGenerator idGenerator = mock(IdGenerator.class);
    private final ${className}ServiceImpl service = new ${className}ServiceImpl(mapper, idGenerator);

<#if hasTenantId>
    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

</#if>
    @Test
    void getById_notFound_throws() {
        when(mapper.selectById("missing")).thenReturn(null);
        assertThatThrownBy(() -> service.getById("missing")).isInstanceOf(BusinessException.class);
    }

    @Test
    void create_insertsRow() {
<#if hasTenantId>
        TenantContext.set("default");
</#if>
        when(idGenerator.newId("${idPrefix}")).thenReturn("${idPrefix}1");
        ${className}CreateRequest request = new ${className}CreateRequest(<#list formColumns as c>null<#if c?has_next>, </#if></#list>);
        service.create(request);
        verify(mapper).insert(any(${className}Entity.class));
    }
}
