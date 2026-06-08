package ${packageName}.dto;
<#list formImports as imp>
import ${imp};
</#list>
<#assign needNotBlank = false><#assign needNotNull = false>
<#list formColumns as c><#if !c.nullable><#if c.javaType == "String"><#assign needNotBlank = true><#else><#assign needNotNull = true></#if></#if></#list>
<#if needNotBlank>import jakarta.validation.constraints.NotBlank;
</#if>
<#if needNotNull>import jakarta.validation.constraints.NotNull;
</#if>

/**
 * Generated create request for ${tableComment} (form fields only; template single-crud ${templateVersion}).
 * Non-nullable columns carry @NotBlank/@NotNull so the controller's @Valid actually enforces them.
 */
public record ${className}CreateRequest(
<#list formColumns as c>
        <#if !c.nullable><#if c.javaType == "String">@NotBlank <#else>@NotNull </#if></#if>${c.javaType} ${c.fieldName}<#if c?has_next>,</#if>
</#list>
) {}
