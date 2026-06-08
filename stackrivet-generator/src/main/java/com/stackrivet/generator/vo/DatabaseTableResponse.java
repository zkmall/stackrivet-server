package com.stackrivet.generator.vo;

/** A physical DB table offered for import. */
public record DatabaseTableResponse(
        String tableName,
        String tableComment
) {}
