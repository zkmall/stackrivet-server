package ${packageName}.dto;
<#list formImports as imp>
import ${imp};
</#list>

/** Generated update request for ${tableComment} (null fields unchanged; template single-crud ${templateVersion}). */
public record ${className}UpdateRequest(
<#list formColumns as c>
        ${c.javaType} ${c.fieldName}<#if c?has_next>,</#if>
</#list>
) {}
