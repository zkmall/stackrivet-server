package com.stackrivet.generator.vo;

import com.stackrivet.generator.entity.GenColumnEntity;

/** Outbound per-column generation config. */
public record GenColumnResponse(
        String id,
        String columnName,
        String columnType,
        String javaType,
        String tsType,
        String fieldName,
        String fieldLabel,
        Boolean primaryKey,
        Boolean nullable,
        Boolean listVisible,
        Boolean formVisible,
        Boolean queryEnabled,
        String queryType,
        String controlType,
        String dictCode,
        String validationRules,
        Integer sortOrder
) {
    public static GenColumnResponse from(GenColumnEntity e) {
        if (e == null) return null;
        return new GenColumnResponse(
                e.getId(), e.getColumnName(), e.getColumnType(), e.getJavaType(), e.getTsType(),
                e.getFieldName(), e.getFieldLabel(), e.getPrimaryKey(), e.getNullable(),
                e.getListVisible(), e.getFormVisible(), e.getQueryEnabled(), e.getQueryType(),
                e.getControlType(), e.getDictCode(), e.getValidationRules(), e.getSortOrder());
    }
}
