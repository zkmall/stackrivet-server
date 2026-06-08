package com.stackrivet.system.dict.vo;

import com.stackrivet.system.dict.entity.SysDictItemEntity;

import java.time.LocalDateTime;

public record DictItemResponse(
        String id,
        String dictTypeId,
        String label,
        String value,
        String color,
        Integer sortOrder,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static DictItemResponse from(SysDictItemEntity e) {
        if (e == null) return null;
        return new DictItemResponse(
                e.getId(), e.getDictTypeId(),
                e.getLabel(), e.getValue(), e.getColor(),
                e.getSortOrder(), e.getStatus(),
                e.getCreatedAt(), e.getUpdatedAt()
        );
    }
}
