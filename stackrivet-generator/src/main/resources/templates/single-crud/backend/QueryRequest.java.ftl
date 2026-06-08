package ${packageName}.dto;

import com.stackrivet.common.web.PageQuery;
<#list queryImports as imp>
import ${imp};
</#list>

/** Generated paged query for ${tableComment} (template single-crud ${templateVersion}). */
public record ${className}QueryRequest(
<#list queryColumns as c>
        ${c.javaType} ${c.fieldName},
</#list>
        Integer page,
        Integer pageSize
) implements PageQuery {
}
