package com.stackrivet.system.dept.vo;

import com.stackrivet.system.dept.entity.SysDeptEntity;

import java.time.LocalDateTime;

public record DeptResponse(
        String id,
        String parentId,
        String name,
        String code,
        Integer sortOrder,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static DeptResponse from(SysDeptEntity e) {
        if (e == null) return null;
        return new DeptResponse(
                e.getId(), e.getParentId(), e.getName(), e.getCode(),
                e.getSortOrder(), e.getStatus(),
                e.getCreatedAt(), e.getUpdatedAt()
        );
    }
}
