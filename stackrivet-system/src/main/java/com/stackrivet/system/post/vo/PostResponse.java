package com.stackrivet.system.post.vo;

import com.stackrivet.system.post.entity.SysPostEntity;

import java.time.LocalDateTime;

public record PostResponse(
        String id,
        String code,
        String name,
        Integer sortOrder,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static PostResponse from(SysPostEntity e) {
        if (e == null) return null;
        return new PostResponse(
                e.getId(), e.getCode(), e.getName(),
                e.getSortOrder(), e.getStatus(),
                e.getCreatedAt(), e.getUpdatedAt()
        );
    }
}
