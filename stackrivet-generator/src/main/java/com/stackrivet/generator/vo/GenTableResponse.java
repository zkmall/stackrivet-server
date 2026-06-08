package com.stackrivet.generator.vo;

import com.stackrivet.generator.entity.GenColumnEntity;
import com.stackrivet.generator.entity.GenTableEntity;

import java.time.LocalDateTime;
import java.util.List;

/** Outbound imported-table view; columns are populated for the detail endpoint only. */
public record GenTableResponse(
        String id,
        String tableName,
        String tableComment,
        String className,
        String moduleName,
        String featureName,
        String packageName,
        String templateType,
        String author,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<GenColumnResponse> columns
) {
    public static GenTableResponse summary(GenTableEntity e) {
        return of(e, List.of());
    }

    public static GenTableResponse of(GenTableEntity e, List<GenColumnEntity> columns) {
        if (e == null) return null;
        return new GenTableResponse(
                e.getId(), e.getTableName(), e.getTableComment(), e.getClassName(),
                e.getModuleName(), e.getFeatureName(), e.getPackageName(), e.getTemplateType(),
                e.getAuthor(), e.getStatus(), e.getCreatedAt(), e.getUpdatedAt(),
                columns.stream().map(GenColumnResponse::from).toList());
    }
}
