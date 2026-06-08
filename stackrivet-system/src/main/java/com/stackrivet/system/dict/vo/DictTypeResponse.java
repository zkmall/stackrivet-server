package com.stackrivet.system.dict.vo;

import com.stackrivet.system.dict.entity.SysDictTypeEntity;

import java.time.LocalDateTime;

public record DictTypeResponse(
        String id,
        String code,
        String name,
        String status,
        String remark,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static DictTypeResponse from(SysDictTypeEntity e) {
        if (e == null) return null;
        return new DictTypeResponse(
                e.getId(), e.getCode(), e.getName(),
                e.getStatus(), e.getRemark(),
                e.getCreatedAt(), e.getUpdatedAt()
        );
    }
}
