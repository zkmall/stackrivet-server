package com.stackrivet.generator.vo;

import com.stackrivet.generator.entity.GenHistoryEntity;

import java.time.LocalDateTime;

/** Generation run history row. */
public record GenHistoryResponse(
        String id,
        String genTableId,
        String action,
        String operatorId,
        Integer fileCount,
        LocalDateTime createdAt) {

    public static GenHistoryResponse from(GenHistoryEntity e) {
        if (e == null) return null;
        return new GenHistoryResponse(e.getId(), e.getGenTableId(), e.getAction(),
                e.getOperatorId(), e.getFileCount(), e.getCreatedAt());
    }
}
