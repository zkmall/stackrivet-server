package ${packageName}.vo;

import ${packageName}.entity.${className}Entity;
<#list javaImports as imp>
import ${imp};
</#list>
<#assign exposedColumns = columns?filter(c -> c.columnName != "tenant_id" && c.columnName != "deleted" && c.columnName != "deleted_at")>

/**
 * Generated response view for ${tableComment} (template single-crud ${templateVersion}).
 * Internal infrastructure columns (tenant_id, deleted, deleted_at) are intentionally
 * excluded — the API never exposes the full DB column set.
 */
public record ${className}Response(
<#list exposedColumns as c>
        ${c.javaType} ${c.fieldName}<#if c?has_next>,</#if>
</#list>
) {
    public static ${className}Response from(${className}Entity e) {
        if (e == null) return null;
        return new ${className}Response(
<#list exposedColumns as c>
                e.get${c.capField}()<#if c?has_next>,</#if>
</#list>
        );
    }
}
